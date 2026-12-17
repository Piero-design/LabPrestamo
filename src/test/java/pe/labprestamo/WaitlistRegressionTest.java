package pe.labprestamo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WaitlistRegressionTest extends QueueIntegration {
    @Test void emptyQueueAndRenewal() throws Exception {
        open();
        var planning=context.getBean(PlanningService.class);
        mvc.perform(get("/api/reservations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/equipment?start="+start+"&end="+end).with(user(owner).roles("ESTUDIANTE")))
            .andExpect(status().isOk()).andExpect(jsonPath("$[3].AVAILABLE").value(true))
            .andExpect(jsonPath("$[3].waitlist_count").value(0));
        long id=lab.reserveAndReturnId(owner,4,start,end,"Laboratorio");
        db.update("UPDATE reservation SET status='PRESTADO',starts_at=CURRENT_TIMESTAMP WHERE id=?",id);
        try {
            planning.request(id,owner,end.plusHours(1));
            long request=db.queryForObject("SELECT id FROM renewal_request WHERE reservation_id=?",Long.class,id);
            planning.decide(request,admin,true,"Conforme");
            assertEquals(end.plusHours(1),db.queryForObject("SELECT ends_at FROM reservation WHERE id=?",java.time.LocalDateTime.class,id));
            assertEquals("RENOVACION",planning.alerts(owner).get(0).get("kind"));
            assertTrue(planning.alerts(other).isEmpty());
        } finally { db.update("DELETE FROM renewal_request WHERE reservation_id=?",id); }
    }
}
