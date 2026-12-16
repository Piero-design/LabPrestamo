package pe.labprestamo;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class WaitlistService {
    private final JdbcTemplate db;
    private final LabService lab;

    private final WaitlistQueries queries;
    private final WaitlistNotifier notifier;

    public WaitlistService(JdbcTemplate db, LabService lab, WaitlistQueries queries, WaitlistNotifier notifier) {
        this.db = db;
        this.lab = lab;
        this.queries = queries;
        this.notifier = notifier;
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT,message);
    }

    private String lockEquipment(long equipmentId) {
        return db.queryForList("SELECT state FROM equipment WHERE id=? FOR UPDATE",String.class,equipmentId)
            .stream().findFirst().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Equipo no encontrado"));
    }

    private void audit(String actor,String action,long id,String detail) {
        db.update("""
            INSERT INTO audit_event(username,action,entity_type,entity_id,detail)
            VALUES (?,?,'LISTA_ESPERA',?,?)
            """,actor,action,Long.toString(id),detail);
    }

    public long enlist(String username,long equipmentId,LocalDateTime start,LocalDateTime end) {
        // The user lock serializes the global limit across different equipment.
        db.queryForObject("SELECT username FROM app_user WHERE username=? FOR UPDATE",String.class,username);
        String state = lockEquipment(equipmentId);
        if (start == null || end == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Indica inicio y fin");
        }
        start = start.truncatedTo(ChronoUnit.MICROS);
        end = end.truncatedTo(ChronoUnit.MICROS);
        if (!end.isAfter(start) || !start.isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El inicio debe ser futuro y anterior al fin");
        }
        if (db.queryForObject("""
            SELECT COUNT(*) FROM waitlist_entry WHERE username=? AND equipment_id=?
            AND starts_at=? AND ends_at=? AND status='ACTIVA'
            """,Integer.class,username,equipmentId,start,end)>0) {
            throw conflict("Inscripción duplicada");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM waitlist_entry WHERE username=? AND status='ACTIVA'",
                Integer.class,username)>=5) {
            throw conflict("Has alcanzado el límite de 5 entradas activas en la lista de espera");
        }
        if (!lab.occupied(equipmentId,start,end) && "OPERATIVO".equals(state)) {
            throw conflict("El equipo ya está disponible para ese intervalo");
        }
        long id = db.queryForObject("""
            SELECT id FROM FINAL TABLE (INSERT INTO waitlist_entry
            (equipment_id,username,starts_at,ends_at,status,created_at) VALUES (?,?,?,?,'ACTIVA',?))
            """,Long.class,equipmentId,username,start,end,LocalDateTime.now());
        audit(username,"CREAR_LISTA_ESPERA",id,"Inscripción para equipo "+equipmentId);
        return id;
    }

    public void markRead(long id, String username) {
        var rows = db.queryForList("SELECT username,read_at FROM waitlist_notification WHERE id=? FOR UPDATE",id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Aviso no encontrado");
        var row = rows.get(0);
        if (!username.equals(row.get("username"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"El aviso pertenece a otro usuario");
        }
        if (row.get("read_at") != null) throw conflict("El aviso ya fue leído");
        db.update("UPDATE waitlist_notification SET read_at=? WHERE id=?",LocalDateTime.now(),id);
    }

    private record Entry(long id, long equipmentId, String state, String owner,
                         LocalDateTime start, LocalDateTime end, String status) {
        void requireActive() {
            if (!"ACTIVA".equals(status)) throw conflict("La entrada ya no está activa");
        }
    }

    private Entry lockEntry(long id) {
        var equipmentIds = db.queryForList("SELECT equipment_id FROM waitlist_entry WHERE id=?",Long.class,id);
        if (equipmentIds.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Entrada no encontrada");
        long equipmentId = equipmentIds.get(0);
        String state = lockEquipment(equipmentId);
        return db.queryForObject("""
            SELECT username,starts_at,ends_at,status FROM waitlist_entry
            WHERE id=? AND equipment_id=? FOR UPDATE
            """,(rs,i)->new Entry(id,equipmentId,state,rs.getString("username"),
                rs.getObject("starts_at",LocalDateTime.class),rs.getObject("ends_at",LocalDateTime.class),
                rs.getString("status")),id,equipmentId);
    }

    private boolean hasPriority(Entry entry) {
        return queries.priority(entry.equipmentId()).stream().anyMatch(candidate -> candidate.id()==entry.id());
    }

    public void cancelByStudent(long id, String username) {
        Entry entry = lockEntry(id);
        if (!entry.owner().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"La entrada pertenece a otro usuario");
        }
        cancel(entry,username,false);
    }

    public void cancelByAdmin(long id, String actor) {
        cancel(lockEntry(id),actor,true);
    }

    private void cancel(Entry entry, String actor, boolean administrative) {
        entry.requireActive();
        boolean notify = administrative && hasPriority(entry);
        db.update("""
            UPDATE waitlist_entry SET status='CANCELADA',cancelled_at=?,cancelled_by=? WHERE id=?
            """,LocalDateTime.now(),administrative ? actor : null,entry.id());
        audit(actor,"CANCELAR_LISTA_ESPERA",entry.id(),"Cancelación "+(administrative ? "administrativa" : "propia"));
        if (notify) notifier.reevaluateInterval(entry.equipmentId(),entry.start(),entry.end());
    }

    private static void requireFuture(Entry entry) {
        if (!entry.start().isAfter(LocalDateTime.now())) {
            throw conflict("El intervalo solicitado ya comenzó o ha vencido");
        }
    }

    public long convert(long id, String actor) {
        Entry entry = lockEntry(id);
        entry.requireActive();
        requireFuture(entry);
        if (!"OPERATIVO".equals(entry.state())) throw conflict("El equipo requiere mantenimiento");
        if (lab.occupied(entry.equipmentId(),entry.start(),entry.end())) {
            throw conflict("El equipo ya está reservado en ese horario o tiene una devolución pendiente.");
        }
        if (!hasPriority(entry)) {
            requireFuture(entry);
            throw conflict("Hay una solicitud anterior con prioridad en la lista de espera");
        }

        long reservationId;
        try {
            reservationId = lab.reserveAndReturnId(entry.owner(),entry.equipmentId(),entry.start(),entry.end(),
                "Convertido desde lista de espera (entrada #"+id+")");
        } catch (ResponseStatusException ex) {
            // A start reached during RF-05 is a conversion conflict, not an invalid request.
            if (ex.getStatusCode().value()==400) requireFuture(entry);
            throw ex;
        }
        requireFuture(entry);
        db.update("""
            UPDATE waitlist_entry SET status='CONVERTIDA',converted_at=?,reservation_id=? WHERE id=?
            """,LocalDateTime.now(),reservationId,id);
        audit(actor,"CONVERTIR_LISTA_ESPERA",id,"Reserva pendiente #"+reservationId);
        return reservationId;
    }
}
