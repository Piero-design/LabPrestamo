package pe.labprestamo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class WaitlistQueries {
    private final JdbcTemplate db;

    public WaitlistQueries(JdbcTemplate db) {
        this.db = db;
    }

    // Both sides use the same instant, including after a lock wait.
    private static final String ENTRIES = """
        SELECT w.*, e.code, e.name, u.name student_name,
               (w.status='ACTIVA' AND w.starts_at>? AND e.state='OPERATIVO'
                 AND NOT EXISTS (%s)) eligible
        FROM waitlist_entry w JOIN equipment e ON e.id=w.equipment_id
        JOIN app_user u ON u.username=w.username
        """.formatted(AvailabilityPolicy.blockers("w.equipment_id","w.starts_at","w.ends_at"));

    private static final String RANKED = """
        SELECT a.id,a.equipment_id,a.code,a.name,a.starts_at,a.ends_at,a.status,a.created_at,
               a.username,a.student_name,a.eligible,
               CASE WHEN a.status='ACTIVA' THEN 1+COUNT(b.id) END AS position
        FROM (%s) a LEFT JOIN (%s) b
          ON a.status='ACTIVA' AND b.status='ACTIVA' AND a.equipment_id=b.equipment_id
          AND b.starts_at<a.ends_at AND b.ends_at>a.starts_at
          AND (b.created_at,b.id)<(a.created_at,a.id)
          AND (NOT a.eligible OR b.eligible)
        GROUP BY a.id,a.equipment_id,a.code,a.name,a.starts_at,a.ends_at,a.status,a.created_at,
                 a.username,a.student_name,a.eligible
        """.formatted(ENTRIES,ENTRIES);

    private static final String FIELDS = "id,equipment_id,code,name,starts_at,ends_at,status,created_at,position";

    public List<Map<String,Object>> history(String username) {
        var now = LocalDateTime.now();
        return db.queryForList("SELECT "+FIELDS+" FROM ("+RANKED+
            ") q WHERE username=? ORDER BY created_at DESC,id DESC",now,now,username);
    }

    public List<Map<String,Object>> all() {
        var now = LocalDateTime.now();
        return db.queryForList("SELECT "+FIELDS+",username,student_name FROM ("+RANKED+
            ") q ORDER BY code,created_at,id",now,now);
    }

    public record Candidate(long id, String username, String name, LocalDateTime start, LocalDateTime end) {}

    public List<Candidate> priority(long equipmentId) {
        var now = LocalDateTime.now();
        return db.query("SELECT * FROM ("+RANKED+
            ") q WHERE equipment_id=? AND eligible AND position=1 ORDER BY created_at,id",
            (rs,i)->new Candidate(rs.getLong("id"),rs.getString("username"),rs.getString("name"),
                rs.getObject("starts_at",LocalDateTime.class),rs.getObject("ends_at",LocalDateTime.class)),
            now,now,equipmentId);
    }

    static final String UNREAD = """
        SELECT n.id,e.name equipment_name,n.starts_at,n.ends_at,n.created_at,n.message
        FROM waitlist_notification n JOIN equipment e ON e.id=n.equipment_id
        WHERE n.username=? AND n.read_at IS NULL ORDER BY n.created_at,n.id
        """;

    public List<Map<String,Object>> unread(String username) {
        return db.query(UNREAD,(rs,i)->Map.<String,Object>of(
            "kind","LISTA_ESPERA","id",rs.getLong("id"),"equipment_name",rs.getString("equipment_name"),
            "starts_at",rs.getObject("starts_at",LocalDateTime.class),
            "ends_at",rs.getObject("ends_at",LocalDateTime.class),
            "created_at",rs.getObject("created_at",LocalDateTime.class),
            "message",rs.getString("message")),username);
    }
}
