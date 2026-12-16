package pe.labprestamo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistCancellationTest extends WaitlistDbTest {
    @Test void ownershipBeforeStatusAndRecalculation() {
        long id=service.enlist("a",1,start,end);
        service.enlist("b",1,start.plusMinutes(5),end);
        release();
        error(404,()->service.cancelByStudent(-1,"a"));
        error(403,()->service.cancelByStudent(id,"b"));
        service.cancelByStudent(id,"a");
        error(403,()->service.cancelByStudent(id,"admin"));
        error(409,()->service.cancelByStudent(id,"a"));
        error(409,()->service.cancelByAdmin(id,"admin"));
        assertEquals(1L,queries.history("b").get(0).get("position"));
        assertEquals(0,count("waitlist_notification"));
        verifyCancellation(id,"a",null);
        db.update("UPDATE waitlist_entry SET status='CONVERTIDA' WHERE id=?",id);
        error(409,()->service.cancelByStudent(id,"a"));
        error(409,()->service.cancelByAdmin(id,"admin"));
        assertEquals(3,count("audit_event"));
    }

    @Test void adminFreesTwoIntervals() {
        long id=service.enlist("a",1,start,end);
        service.enlist("b",1,start,start.plusMinutes(30));
        service.enlist("c",1,start.plusMinutes(30),end);
        release();
        service.cancelByAdmin(id,"admin");
        verifyCancellation(id,"admin","admin");
        assertEquals(1,queries.unread("b").size());
        assertEquals(1,queries.unread("c").size());
    }

    @Test void noNoticeForBlockedOrSecondary() {
        long first=service.enlist("a",1,start,end);
        long second=service.enlist("b",1,start,end);
        long third=service.enlist("c",1,start,end);
        long other=service.enlist("a",2,start,end);
        service.enlist("b",2,start,end);
        service.cancelByAdmin(other,"admin");
        release();
        service.cancelByAdmin(second,"admin");
        db.update("INSERT INTO reservation(username,equipment_id,starts_at,ends_at,status,reason) VALUES('a',1,?,?,'PENDIENTE','Prueba')",start,end);
        service.cancelByAdmin(first,"admin");
        assertEquals(0,count("waitlist_notification"));
        assertEquals(third,queries.history("c").get(0).get("id"));
    }

    private void verifyCancellation(long id,String actor,String cancelledBy) {
        var row=db.queryForMap("SELECT * FROM waitlist_entry WHERE id=?",id);
        assertEquals("CANCELADA",row.get("status"));
        assertNotNull(row.get("cancelled_at"));
        assertEquals(cancelledBy,row.get("cancelled_by"));
        assertEquals(actor,db.queryForObject("SELECT username FROM audit_event WHERE action='CANCELAR_LISTA_ESPERA' AND entity_id=?",String.class,""+id));
    }
}
