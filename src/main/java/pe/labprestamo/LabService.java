package pe.labprestamo;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LabService {
    private final JdbcTemplate db;
    private final AvailabilityPolicy availability;
    private final WaitlistNotifier notifier;

    public LabService(JdbcTemplate db, AvailabilityPolicy availability,
                     @Autowired(required=false) WaitlistNotifier notifier) {
        this.db = db;
        this.availability = availability;
        this.notifier = notifier;
    }

    static String required(String value, int max) {
        if (value == null || value.isBlank() || value.trim().length() > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Completa los campos y respeta su longitud máxima.");
        }
        return value.trim();
    }
    static void interval(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El fin debe ser posterior al inicio.");
        }
    }
    private Map<String, Object> one(String sql, Object... args) {
        var rows = db.queryForList(sql, args);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro no encontrado.");
        return rows.get(0);
    }
    private void conflict(String message) { throw new ResponseStatusException(HttpStatus.CONFLICT, message); }

    public List<Map<String, Object>> equipment(LocalDateTime start, LocalDateTime end) {
        if (start == null && end == null) return db.queryForList("SELECT * FROM equipment ORDER BY code");
        interval(start, end);
        String sql = """
            SELECT catalog.*, (NOT catalog.available AND catalog."waitlist_count">0) AS "has_waitlist"
            FROM (
                SELECT e.*, (e.state='OPERATIVO' AND NOT EXISTS (%s)) AS available,
                       COALESCE(w.total,0) AS "waitlist_count"
                FROM equipment e LEFT JOIN (
                    SELECT equipment_id,COUNT(*) total FROM waitlist_entry
                    WHERE status='ACTIVA' AND starts_at<? AND ends_at>? GROUP BY equipment_id
                ) w ON e.id=w.equipment_id
            ) catalog ORDER BY catalog.code
            """.formatted(AvailabilityPolicy.blockers("e.id","?","?"));
        return db.queryForList(sql,end,start,end,start);
    }

    @Transactional
    public void saveEquipment(Long id, String code, String name, String category, String state) {
        code = required(code,40); name = required(name,120); category = required(category,80);
        if (!List.of("OPERATIVO","MANTENIMIENTO").contains(state == null ? "" : state))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Estado inválido.");
        if (id == null) {
            db.update("INSERT INTO equipment(code,name,category,state) VALUES (?,?,?,?)",code,name,category,state);
        } else {
            var previous = one("SELECT * FROM equipment WHERE id=? FOR UPDATE",id);
            String previousState = (String)previous.get("STATE");
            if (state.equals("MANTENIMIENTO") && db.queryForObject("SELECT COUNT(*) FROM reservation WHERE equipment_id=? AND (status='PRESTADO' OR (status IN ('PENDIENTE','APROBADA') AND ends_at>CURRENT_TIMESTAMP))",Integer.class,id)>0)
                conflict("Cancela o rechaza las reservas vigentes y recibe los préstamos antes de pasar a mantenimiento.");
            db.update("UPDATE equipment SET code=?,name=?,category=?,state=? WHERE id=?",code,name,category,state,id);
            if (previousState.equals("MANTENIMIENTO") && state.equals("OPERATIVO") && notifier != null) {
                notifier.reevaluateAll(id);
            }
        }
    }

    @Transactional
    public void reserve(String username, long equipmentId, LocalDateTime start, LocalDateTime end, String reason) {
        reserveAndReturnId(username,equipmentId,start,end,reason);
    }

    public boolean occupied(long equipmentId, LocalDateTime start, LocalDateTime end) {
        return availability.occupied(equipmentId,start,end,-1);
    }

    @Transactional
    public long reserveAndReturnId(String username, long equipmentId, LocalDateTime start,
                                   LocalDateTime end, String reason) {
        interval(start,end); reason=required(reason,500);
        if (!start.isAfter(LocalDateTime.now())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El inicio debe estar en el futuro.");
        // Every reservation transition takes the equipment lock first to serialize conflicting requests.
        var equipment=one("SELECT * FROM equipment WHERE id=? FOR UPDATE",equipmentId);
        if (!equipment.get("STATE").equals("OPERATIVO")) conflict("El equipo está en mantenimiento.");
        checkAvailability(equipmentId,start,end,-1);
        return db.queryForObject("""
            SELECT id FROM FINAL TABLE (
                INSERT INTO reservation(equipment_id,username,starts_at,ends_at,reason,status)
                VALUES (?,?,?,?,?,'PENDIENTE'))
            """, Long.class,equipmentId,username,start,end,reason);
    }

    private void checkAvailability(long equipmentId, LocalDateTime start, LocalDateTime end, long excludeId) {
        if (availability.occupied(equipmentId,start,end,excludeId)) conflict("El equipo ya está reservado en ese horario o tiene una devolución pendiente.");
    }

    public List<Map<String,Object>> reservations(String username) {
        String sql="SELECT r.*,e.name AS equipment_name,e.code,u.name AS student_name FROM reservation r JOIN equipment e ON e.id=r.equipment_id JOIN app_user u ON u.username=r.username";
        if (username==null) return db.queryForList(sql+" ORDER BY r.id DESC");
        return db.queryForList(sql+" WHERE r.username=? ORDER BY r.id DESC",username);
    }

    @Transactional
    public void transition(long id, String action, String username, boolean admin, String note, boolean damaged) {
        var original=one("SELECT equipment_id FROM reservation WHERE id=?",id);
        long equipmentId=((Number)original.get("EQUIPMENT_ID")).longValue();
        var equipment=one("SELECT * FROM equipment WHERE id=? FOR UPDATE",equipmentId);
        var row=one("SELECT * FROM reservation WHERE id=? FOR UPDATE",id);
        String status=(String)row.get("STATUS");
        LocalDateTime start=((Timestamp)row.get("STARTS_AT")).toLocalDateTime();
        LocalDateTime end=((Timestamp)row.get("ENDS_AT")).toLocalDateTime();
        LocalDateTime now=LocalDateTime.now();
        boolean wasOverdue = false;

        if (action.equals("cancel")) {
            if (!username.equals(row.get("USERNAME"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Solo puedes cancelar tus reservas.");
            if (!List.of("PENDIENTE","APROBADA").contains(status) || !start.isAfter(now)) conflict("La reserva ya no puede cancelarse.");
            db.update("UPDATE reservation SET status='CANCELADA' WHERE id=?",id);
            if (notifier != null) notifier.reevaluateInterval(equipmentId, start, end);
            return;
        }
        if (!admin) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Esta acción requiere el rol encargado.");
        switch(action) {
            case "approve", "reject" -> {
                if (!status.equals("PENDIENTE")) conflict("La solicitud ya fue atendida.");
                if (action.equals("approve")) {
                    if (!end.isAfter(now)) conflict("El horario de la reserva ya terminó.");
                    if (!equipment.get("STATE").equals("OPERATIVO")) conflict("Equipo en mantenimiento.");
                    checkAvailability(equipmentId,start,end,id);
                } else note=required(note,500);
                db.update("UPDATE reservation SET status=?,decided_by=?,decision_note=? WHERE id=?",action.equals("approve")?"APROBADA":"RECHAZADA",username,note,id);
                if (action.equals("reject") && notifier != null) notifier.reevaluateInterval(equipmentId, start, end);
            }
            case "deliver" -> {
                if (!status.equals("APROBADA")) conflict("Solo se entregan reservas aprobadas.");
                if (now.isBefore(start) || !now.isBefore(end)) conflict("La entrega debe realizarse dentro del horario reservado.");
                if (!equipment.get("STATE").equals("OPERATIVO")) conflict("Equipo en mantenimiento.");
                if (db.queryForObject("SELECT COUNT(*) FROM reservation WHERE equipment_id=? AND status='PRESTADO'",Integer.class,equipmentId)>0) conflict("El equipo aún no ha sido devuelto.");
                db.update("UPDATE reservation SET status='PRESTADO',delivered_at=?,delivered_by=?,initial_condition=? WHERE id=?",now,username,required(note,500),id);
            }
            case "return" -> {
                if (!status.equals("PRESTADO")) conflict("Solo se reciben préstamos abiertos.");
                // Capture overdue before changing status
                wasOverdue = end.isBefore(now);
                db.update("UPDATE reservation SET status='DEVUELTO',returned_at=?,returned_by=?,final_condition=? WHERE id=?",now,username,required(note,500),id);
                if (damaged) {
                    db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=?",equipmentId);
                } else if (notifier != null) {
                    if (wasOverdue) {
                        notifier.reevaluateAll(equipmentId);
                    } else {
                        notifier.reevaluateInterval(equipmentId, start, end);
                    }
                }
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Acción inválida.");
        }
    }


    private void audit(String username, String action, String type, Object id, String detail) {
        db.update("INSERT INTO audit_event(username,action,entity_type,entity_id,detail) VALUES (?,?,?,?,?)",
            username, action, type, id == null ? null : String.valueOf(id), detail);
    }

    public Map<String,Object> dashboard() {
        return Map.of(
            "equipmentTotal", db.queryForObject("SELECT COUNT(*) FROM equipment", Integer.class),
            "equipmentOperational", db.queryForObject("SELECT COUNT(*) FROM equipment WHERE state='OPERATIVO'", Integer.class),
            "equipmentMaintenance", db.queryForObject("SELECT COUNT(*) FROM equipment WHERE state='MANTENIMIENTO'", Integer.class),
            "pendingReservations", db.queryForObject("SELECT COUNT(*) FROM reservation WHERE status='PENDIENTE'", Integer.class),
            "activeLoans", db.queryForObject("SELECT COUNT(*) FROM reservation WHERE status='PRESTADO'", Integer.class),
            "overdueLoans", db.queryForObject("SELECT COUNT(*) FROM reservation WHERE status='PRESTADO' AND ends_at<CURRENT_TIMESTAMP", Integer.class),
            "openIncidents", db.queryForObject("SELECT COUNT(*) FROM maintenance_ticket WHERE status<>'RESUELTO'", Integer.class)
        );
    }

    @Transactional
    public void createMaintenance(String username, long equipmentId, String title, String description, String priority) {
        title = required(title,140); description = required(description,1000);
        if (!List.of("BAJA","MEDIA","ALTA","CRITICA").contains(priority == null ? "" : priority))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Prioridad inválida.");
        one("SELECT id FROM equipment WHERE id=? FOR UPDATE", equipmentId);
        var key = db.queryForObject("SELECT COUNT(*) FROM maintenance_ticket WHERE equipment_id=? AND status<>'RESUELTO'", Integer.class, equipmentId);
        if (key != null && key > 0) conflict("Este equipo ya tiene una incidencia abierta.");
        db.update("INSERT INTO maintenance_ticket(equipment_id,reported_by,title,description,priority,status) VALUES (?,?,?,?,?,'ABIERTO')",
            equipmentId, username, title, description, priority);
        db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=?", equipmentId);
        audit(username,"CREAR_INCIDENCIA","EQUIPO",equipmentId,title);
    }

    public List<Map<String,Object>> maintenanceTickets() {
        return db.queryForList("SELECT m.*,e.code,e.name AS equipment_name,u.name AS reporter_name FROM maintenance_ticket m JOIN equipment e ON e.id=m.equipment_id JOIN app_user u ON u.username=m.reported_by ORDER BY m.created_at DESC");
    }

    @Transactional
    public void updateMaintenance(long id, String username, String status, String resolution) {
        var original = one("SELECT equipment_id FROM maintenance_ticket WHERE id=?",id);
        long equipmentId = ((Number)original.get("EQUIPMENT_ID")).longValue();
        var equipment = one("SELECT * FROM equipment WHERE id=? FOR UPDATE",equipmentId);
        String previousState = (String)equipment.get("STATE");
        var ticket = one("SELECT * FROM maintenance_ticket WHERE id=? FOR UPDATE",id);
        if ("RESUELTO".equals(ticket.get("STATUS"))) conflict("La incidencia ya está resuelta; registra una nueva si corresponde.");
        if (!List.of("ABIERTO","EN_PROCESO","RESUELTO").contains(status == null ? "" : status))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Estado de incidencia inválido.");
        if (status.equals("RESUELTO")) {
            resolution = required(resolution,1000);
            db.update("UPDATE maintenance_ticket SET status=?,resolution=?,closed_at=CURRENT_TIMESTAMP WHERE id=?",status,resolution,id);
            int open = db.queryForObject("SELECT COUNT(*) FROM maintenance_ticket WHERE equipment_id=? AND id<>? AND status<>'RESUELTO'",Integer.class,equipmentId,id);
            if (open == 0) {
                db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=?",equipmentId);
                if (previousState.equals("MANTENIMIENTO") && notifier != null) {
                    notifier.reevaluateAll(equipmentId);
                }
            }
        } else db.update("UPDATE maintenance_ticket SET status=? WHERE id=?",status,id);
        audit(username,"ACTUALIZAR_INCIDENCIA","INCIDENCIA",id,status);
    }

    public List<Map<String,Object>> auditEvents() {
        return db.queryForList("SELECT id,username,action,entity_type,entity_id,detail,created_at FROM audit_event ORDER BY created_at DESC LIMIT 200");
    }
}
