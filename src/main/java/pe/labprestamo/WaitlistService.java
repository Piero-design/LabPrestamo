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

    public WaitlistService(JdbcTemplate db, LabService lab) {
        this.db = db;
        this.lab = lab;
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
}
