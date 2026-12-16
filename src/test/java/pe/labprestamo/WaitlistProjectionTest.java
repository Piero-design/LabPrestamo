package pe.labprestamo;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WaitlistProjectionTest extends WaitlistWebTest {
    final LocalDateTime start=LocalDateTime.now().plusDays(1).withNano(0), end=start.plusHours(1);
    final UserRequestPostProcessor student=user("estudiante").roles("ESTUDIANTE");

    @Test void aggregateOnly() throws Exception {
        mvc.perform(get("/api/equipment").with(student)).andExpect(jsonPath("$[0].waitlist_count").doesNotExist());
        String path="/api/equipment?start="+start+"&end="+end;
        mvc.perform(get(path).with(student)).andExpect(jsonPath("$[0].has_waitlist").value(false))
            .andExpect(jsonPath("$[3].has_waitlist").value(false)).andExpect(jsonPath("$[3].waitlist_count").value(0));
        service.enlist("estudiante2",4,start.plusMinutes(15),end.plusHours(1));
        service.enlist("estudiante",4,end,end.plusHours(1));
        service.cancelByStudent(service.enlist("estudiante",4,start,end),"estudiante");
        mvc.perform(get(path).with(student)).andExpect(jsonPath("$[3].waitlist_count").value(1))
            .andExpect(jsonPath("$[3].has_waitlist").value(true))
            .andExpect(content().string(not(containsString("estudiante2"))))
            .andExpect(content().string(not(containsString("Luis")))).andExpect(jsonPath("$[3].username").doesNotExist());
        db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=4");
        try {
            mvc.perform(get(path).with(student)).andExpect(jsonPath("$[3].AVAILABLE").value(true))
                .andExpect(jsonPath("$[3].waitlist_count").value(1)).andExpect(jsonPath("$[3].has_waitlist").value(false));
        } finally { db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=4"); }
    }

    @Test void appendOwnUnreadOnly() throws Exception {
        for (var state : new String[]{"APROBADA","RECHAZADA","PRESTADO"})
            db.update("INSERT INTO reservation(username,equipment_id,starts_at,ends_at,status,reason) VALUES('estudiante',1,CURRENT_DATE-2,CURRENT_DATE-1,?,'Prueba')",state);
        db.update("INSERT INTO renewal_request(reservation_id,requested_end,status) SELECT id,CURRENT_DATE+1,'PENDIENTE' FROM reservation WHERE status='PRESTADO'");
        db.update("INSERT INTO maintenance_ticket(equipment_id,reported_by,title,description,priority,status) VALUES(1,'estudiante','Test','Test','BAJA','RESUELTO')");
        try {
            String before=mvc.perform(get("/api/alerts").with(student)).andExpect(jsonPath("$",hasSize(5)))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            for (var name : new String[]{"estudiante","estudiante2"}) {
                long entry=service.enlist(name,4,start,end);
                db.update("INSERT INTO waitlist_notification(username,equipment_id,waitlist_entry_id,starts_at,ends_at,message) VALUES(?,4,?,?,?,?)",name,entry,start,end,name);
            }
            long id=db.queryForObject("SELECT id FROM waitlist_notification WHERE username='estudiante'",Long.class);
            for(int i=0;i<2;i++)
                mvc.perform(get("/api/alerts").with(student)).andExpect(jsonPath("$",hasSize(6)))
                    .andExpect(jsonPath("$[5].kind").value("LISTA_ESPERA")).andExpect(jsonPath("$[5].id").value(id))
                    .andExpect(jsonPath("$[5].equipment_name").isNotEmpty()).andExpect(jsonPath("$[5].starts_at").isString())
                    .andExpect(content().string(not(containsString("estudiante2"))));
            mvc.perform(post(READ+id+"/read").with(student).with(csrf())).andExpect(status().isNoContent());
            mvc.perform(get("/api/alerts").with(student)).andExpect(content().json(before,org.springframework.test.json.JsonCompareMode.STRICT));
            assertTrue(db.queryForObject("EXPLAIN "+WaitlistQueries.UNREAD,String.class,"estudiante").contains("IDX_WAITLIST_NOTIF_USER"));
        } finally {
            db.update("DELETE FROM renewal_request");
            db.update("DELETE FROM maintenance_ticket");
        }
    }
}
