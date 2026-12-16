package pe.labprestamo;

import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class AvailabilityPolicy {
    private final JdbcTemplate db;

    public AvailabilityPolicy(JdbcTemplate db) {
        this.db = db;
    }

    // Only internal SQL expressions or placeholders, never request values.
    static String blockers(String equipment, String start, String end) {
        return """
            SELECT 1 FROM reservation r WHERE r.equipment_id=%s AND
            ((r.status IN ('PENDIENTE','APROBADA','PRESTADO') AND r.starts_at<%s AND r.ends_at>%s)
              OR (r.status='PRESTADO' AND r.ends_at<CURRENT_TIMESTAMP))
            """.formatted(equipment, end, start);
    }

    public boolean occupied(long equipment, LocalDateTime start, LocalDateTime end, long excludeId) {
        String sql = "SELECT COUNT(*) FROM (" + blockers("?", "?", "?") + " AND r.id<>?) conflicts";
        return db.queryForObject(sql,Integer.class,equipment,end,start,excludeId) > 0;
    }
}
