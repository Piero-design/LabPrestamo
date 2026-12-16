package pe.labprestamo;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistConversionTest extends WaitlistDbTest {
    @Test void tiesAndPreviousNoticeCannotOverridePriority() {
        long first=service.enlist("a",1,start,end);
        long later=service.enlist("b",1,start.plusMinutes(30),end.plusMinutes(30));
        db.update("UPDATE waitlist_entry SET created_at=CURRENT_DATE");
        db.update("""
            INSERT INTO waitlist_notification(username,waitlist_entry_id,equipment_id,starts_at,ends_at,message)
            SELECT username,id,equipment_id,starts_at,ends_at,'Aviso previo' FROM waitlist_entry WHERE id=?
            """,later);
        release();
        assertTrue(error(409,()->service.convert(later,"admin")).contains("prioridad"));
        assertEquals(0,count("reservation"));
        assertEquals(2,count("audit_event"));
        long reservation=service.convert(first,"admin");
        var row=db.queryForMap("SELECT * FROM reservation WHERE id=?",reservation);
        assertEquals("PENDIENTE",row.get("status"));
        assertEquals("a",row.get("username"));
        assertEquals(1L,row.get("equipment_id"));
        assertEquals(java.sql.Timestamp.valueOf(start),row.get("starts_at"));
        assertEquals(java.sql.Timestamp.valueOf(end),row.get("ends_at"));
        assertEquals("Convertido desde lista de espera (entrada #"+first+")",row.get("reason"));
        var linked=db.queryForMap("SELECT * FROM waitlist_entry WHERE id=?",first);
        assertEquals(reservation,linked.get("reservation_id"));
        assertEquals("CONVERTIDA",linked.get("status"));
        assertNotNull(linked.get("converted_at"));
        assertEquals("admin",db.queryForObject("SELECT username FROM audit_event WHERE action='CONVERTIR_LISTA_ESPERA' AND entity_id=?",String.class,""+first));
        error(409,()->service.convert(first,"admin"));
        error(409,()->service.convert(later,"admin"));
        assertEquals(1,count("reservation"));
        assertEquals("ACTIVA",queries.history("b").get(0).get("status"));
    }

    @Test void blockedEarlierAndContiguousDoNotCompete() {
        service.enlist("a",1,start,end);
        long b=service.enlist("b",1,start.plusMinutes(30),end);
        long c=service.enlist("c",1,end,end.plusHours(1));
        release();
        db.update("INSERT INTO reservation(username,equipment_id,starts_at,ends_at,status,reason) VALUES('a',1,?,?,'APROBADA','Prueba')",start,start.plusMinutes(15));
        service.convert(c,"admin");
        service.convert(b,"admin");
        assertEquals(3,count("reservation"));
    }

    @Test void rejectsMissingCancelledMaintenanceAndExpired() {
        long id=service.enlist("a",1,start,end);
        error(404,()->service.convert(-1,"admin"));
        assertEquals("El equipo requiere mantenimiento",error(409,()->service.convert(id,"admin")));
        release();
        db.update("UPDATE waitlist_entry SET starts_at=CURRENT_TIMESTAMP WHERE id=?",id);
        assertEquals("El intervalo solicitado ya comenzó o ha vencido",error(409,()->service.convert(id,"admin")));
        db.update("UPDATE waitlist_entry SET starts_at=CURRENT_DATE-2,ends_at=CURRENT_DATE-1 WHERE id=?",id);
        error(409,()->service.convert(id,"admin"));
        service.cancelByStudent(id,"a");
        error(409,()->service.convert(id,"admin"));
        assertEquals(0,count("reservation"));
        assertEquals(2,count("audit_event"));
    }

    @Test void failedAuditRollsBackReservationAndLink() {
        long id=service.enlist("a",1,start,end);
        release();
        db.execute("ALTER TABLE audit_event ADD CONSTRAINT deny_conversion CHECK(action<>'CONVERTIR_LISTA_ESPERA')");
        try {
            assertThrows(DataIntegrityViolationException.class,()->service.convert(id,"admin"));
            assertEquals(0,count("reservation"));
            assertEquals(1,count("audit_event"));
            var row=db.queryForMap("SELECT * FROM waitlist_entry WHERE id=?",id);
            assertEquals("ACTIVA",row.get("status"));
            assertNull(row.get("reservation_id"));
            assertNull(row.get("converted_at"));
        } finally {
            db.execute("ALTER TABLE audit_event DROP CONSTRAINT deny_conversion");
        }
    }
}
