package pe.labprestamo;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistRollbackTest extends QueueIntegration {
    void fail(String table,String condition,Runnable action) {
        int before=count("audit_event");
        db.execute("ALTER TABLE "+table+" ADD CONSTRAINT injected_failure CHECK ("+condition+")");
        try { assertThrows(DataIntegrityViolationException.class,action::run); }
        finally { db.execute("ALTER TABLE "+table+" DROP CONSTRAINT injected_failure"); }
        assertEquals(before,count("audit_event"));
    }
    @Test void overdueReturn() {
        open();
        db.update("""
            INSERT INTO reservation(username,equipment_id,starts_at,ends_at,status,reason,delivered_at)
            VALUES ('estudiante2',4,CURRENT_DATE-2,CURRENT_DATE-1,'PRESTADO','Clase',CURRENT_DATE-2)
            """);
        long id=db.queryForObject("SELECT id FROM reservation",Long.class);
        join();
        service.enlist(other,4,start.plusMinutes(15),end);
        service.enlist(owner,4,end,end.plusHours(1));
        service.enlist(other,1,start,end);
        Runnable release=()->lab.transition(id,"return",admin,true,"Conforme",false);
        fail("waitlist_notification","FALSE",release);
        assertEquals(1,count("reservation WHERE status='PRESTADO'"));
        release.run();
        assertEquals(2,count("waitlist_notification"));
        assertEquals(2,count("waitlist_notification WHERE username='estudiante' AND equipment_id=4"));
    }
    @Test void releaseAndAudit() {
        open();
        long reservation=lab.reserveAndReturnId(other,4,start,end,"Prueba");
        join();
        fail("waitlist_notification","FALSE",()->lab.transition(reservation,"cancel",other,false,null,false));
        assertEquals(1,count("reservation WHERE status='PENDIENTE'"));
        assertEquals(0,count("waitlist_notification"));
    }
    @Test void linkAndAudit() {
        long id=join();
        open();
        fail("waitlist_entry","reservation_id IS NULL",()->service.convert(id,admin));
        fail("audit_event","action <> 'CONVERTIR_LISTA_ESPERA'",()->service.convert(id,admin));
        assertEquals(0,count("reservation"));
        assertEquals(1,count("waitlist_entry WHERE status='ACTIVA' AND reservation_id IS NULL"));
    }
    @Test void cancellationAndSignup() {
        fail("audit_event","FALSE",this::join);
        assertEquals(0,count("waitlist_entry"));
        long id=join();
        service.enlist(other,4,start,end);
        open();
        fail("waitlist_notification","FALSE",()->service.cancelByAdmin(id,admin));
        assertEquals(2,count("waitlist_entry WHERE status='ACTIVA'"));
    }
}
