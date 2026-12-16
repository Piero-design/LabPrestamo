package pe.labprestamo;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class AvailabilityPolicyTest extends SqlFixture {
    @Test void returnsInsertedKeyAndKeepsOrdinaryApi() {
        service.reserve("ana",1,start.minusHours(1),start,"Primera");
        assertFalse(service.occupied(1,start,end));
        long id = service.reserveAndReturnId("ana",1,start,end,"Segunda");
        assertEquals("Segunda",db.queryForObject("SELECT reason FROM reservation WHERE id=?",String.class,id));
        assertTrue(service.occupied(1,start,end));
        assertFalse(new AvailabilityPolicy(db).occupied(1,start,end,id));
        rejectedByBoth();
    }

    @Test void overdueBlocksNonOverlapping() {
        reservation(start.minusDays(5),end.minusDays(5),"PRESTADO");
        assertTrue(service.occupied(1,start,end));
        rejectedByBoth();
    }

    @Test void maintenanceIsIndependentOfOccupation() {
        db.update("UPDATE equipment SET state='MANTENIMIENTO'");
        assertFalse(service.occupied(1,start,end));
        rejectedByBoth();
    }

    private void rejectedByBoth() {
        assertFalse(available());
        assertEquals(409,assertThrows(ResponseStatusException.class,
            ()->service.reserve("ana",1,start,end,"Prueba")).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,
            ()->service.reserveAndReturnId("ana",1,start,end,"Prueba")).getStatusCode().value());
    }
}
