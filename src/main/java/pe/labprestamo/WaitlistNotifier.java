package pe.labprestamo;

import java.time.LocalDateTime;
import java.util.function.Predicate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation=Propagation.MANDATORY)
public class WaitlistNotifier {
    private final JdbcTemplate db;
    private final WaitlistQueries queries;

    public WaitlistNotifier(JdbcTemplate db, WaitlistQueries queries) {
        this.db = db;
        this.queries = queries;
    }

    public void reevaluateAll(long equipmentId) {
        notifyEligible(equipmentId, candidate -> true);
    }

    public void reevaluateInterval(long equipmentId, LocalDateTime start, LocalDateTime end) {
        notifyEligible(equipmentId, candidate -> candidate.start().isBefore(end) && candidate.end().isAfter(start));
    }

    private void notifyEligible(long equipmentId, Predicate<WaitlistQueries.Candidate> affected) {
        db.queryForObject("SELECT id FROM equipment WHERE id=? FOR UPDATE",Long.class,equipmentId);
        for (var candidate : queries.priority(equipmentId)) {
            if (!affected.test(candidate)) continue;
            if (db.queryForObject("""
                SELECT COUNT(*) FROM waitlist_notification
                WHERE waitlist_entry_id=? AND read_at IS NULL
                """,Integer.class,candidate.id()) > 0) continue;
            String message = "El equipo %s está disponible para el intervalo %s–%s. Es tu turno en la lista de espera."
                .formatted(candidate.name(),candidate.start(),candidate.end());
            db.update("""
                INSERT INTO waitlist_notification
                    (username,waitlist_entry_id,equipment_id,starts_at,ends_at,message)
                VALUES (?,?,?,?,?,?)
                """,candidate.username(),candidate.id(),equipmentId,candidate.start(),candidate.end(),message);
        }
    }
}
