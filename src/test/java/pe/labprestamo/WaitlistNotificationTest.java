package pe.labprestamo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistNotificationTest extends WaitlistDbTest {
    @Autowired WaitlistNotifier notifier;
    @Autowired PlatformTransactionManager transactions;

    @Test void mandatoryAndReadOnce() {
        service.enlist("a",1,start,end);
        service.enlist("b",1,start.plusMinutes(10),end);
        service.enlist("c",1,end,end.plusHours(1));
        service.enlist("a",2,start,end);
        release();
        assertThrows(IllegalTransactionStateException.class,()->notifier.reevaluateAll(1));
        var tx = new TransactionTemplate(transactions);
        tx.executeWithoutResult(status -> {
            notifier.reevaluateInterval(1,start,end);
            notifier.reevaluateInterval(1,start,end);
        });
        assertEquals(1,count("waitlist_notification"));
        assertTrue(queries.unread("b").isEmpty());
        var row=queries.unread("a").get(0);
        assertEquals("El equipo Equipo está disponible para el intervalo "+start+"–"+end+
            ". Es tu turno en la lista de espera.",row.get("message"));
        long id=(Long)row.get("id");
        error(404,()->service.markRead(-1,"a"));
        error(403,()->service.markRead(id,"b"));
        service.markRead(id,"a");
        error(409,()->service.markRead(id,"a"));
        error(403,()->service.markRead(id,"b"));
        assertTrue(queries.unread("a").isEmpty());
        tx.executeWithoutResult(status -> notifier.reevaluateAll(1));
        assertEquals(3,count("waitlist_notification"));
        assertEquals(1,queries.unread("c").size());
        assertEquals(1,queries.unread("a").size());
    }

    @Test void competitorsOutsideEventAndRollback() {
        service.enlist("a",1,start,end);
        service.enlist("b",1,start.plusMinutes(30),end.plusHours(1));
        release();
        var tx = new TransactionTemplate(transactions);
        tx.executeWithoutResult(status -> notifier.reevaluateInterval(1,end,end.plusHours(1)));
        assertEquals(0,count("waitlist_notification"));
        tx.executeWithoutResult(status -> {
            notifier.reevaluateAll(1);
            assertEquals(1,count("waitlist_notification"));
            status.setRollbackOnly();
        });
        assertEquals(0,count("waitlist_notification"));
    }
}
