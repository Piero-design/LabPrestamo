package pe.labprestamo;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

abstract class WaitlistFixture extends SqlFixture {
    WaitlistQueries queries;

    @BeforeEach void users() {
        queries = new WaitlistQueries(db);
        db.update("INSERT INTO app_user VALUES ('b','x','B','ESTUDIANTE'),('c','x','C','ESTUDIANTE'),('admin','x','Admin','ENCARGADO')");
    }

    long entry(String user,LocalDateTime from,LocalDateTime to) {
        return db.queryForObject("""
            SELECT id FROM FINAL TABLE (INSERT INTO waitlist_entry
            (username,equipment_id,starts_at,ends_at,status,created_at) VALUES (?,1,?,?,'ACTIVA',CURRENT_DATE))
            """,Long.class,user,from,to);
    }
}

class WaitlistQueriesTest extends WaitlistFixture {
    @Test void directOverlapAndPrivacy() {
        long a=entry("ana",start,end);
        long c=entry("c",end,end.plusHours(1));
        entry("b",start.plusMinutes(15),end.plusMinutes(30));
        assertEquals(List.of(a,c),queries.priority(1).stream().map(WaitlistQueries.Candidate::id).toList());
        var row=queries.history("b").get(0);
        assertEquals(3,((Number)row.get("position")).intValue());
        assertFalse(row.containsKey("username"));
        assertFalse(row.containsKey("student_name"));
        assertEquals("Ana",queries.all().get(0).get("student_name"));
        assertEquals(List.of("ana","c","b"),queries.all().stream().map(r->r.get("username")).toList());
    }

    @Test void skipBlockedAndExpired() {
        entry("ana",start.minusDays(3),end);
        entry("b",start,end);
        long c=entry("c",start.plusMinutes(30),end);
        reservation(start,start.plusMinutes(15),"PENDIENTE");
        assertEquals(c,queries.priority(1).get(0).id());
        assertEquals(1L,queries.history("c").get(0).get("position"));
    }

    @Test void maintenanceAndTerminalHistory() {
        entry("ana",start,end);
        entry("b",start,end);
        db.update("UPDATE equipment SET state='MANTENIMIENTO'");
        assertTrue(queries.priority(1).isEmpty());
        assertEquals(2L,queries.history("b").get(0).get("position"));
        db.update("UPDATE waitlist_entry SET status='CANCELADA' WHERE username='ana'");
        entry("ana",start,end);
        var rows=queries.history("ana");
        assertEquals(2L,rows.get(0).get("position"));
        assertNull(rows.get(1).get("position"));
        assertEquals(1L,queries.history("b").get(0).get("position"));
    }
}
