package pe.labprestamo;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistControllerTest extends WaitlistWebTest {
    final LocalDateTime start=LocalDateTime.now().plusDays(1).withNano(0), end=start.plusHours(1);
    private final UserRequestPostProcessor student=user("estudiante").roles("ESTUDIANTE");
    private final UserRequestPostProcessor other=user("estudiante2").roles("ESTUDIANTE");

    @Test void sessionOwnsEntry() throws Exception {
        String input="""
            {"equipment_id":4,"starts_at":"%s","ends_at":"%s","username":"estudiante2"}
            """.formatted(start,end);
        mvc.perform(post(OWN).with(student).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(input))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVA"));
        long id=db.queryForObject("SELECT id FROM waitlist_entry WHERE username='estudiante'",Long.class);
        mvc.perform(get(OWN).with(other)).andExpect(content().json("[]"));
        mvc.perform(get(OWN).with(student)).andExpect(status().isOk()).andExpect(jsonPath("$[0].position").value(1))
            .andExpect(jsonPath("$[0].username").doesNotExist()).andExpect(jsonPath("$[0].student_name").doesNotExist())
            .andExpect(jsonPath("$[0].equipment_id").value(4));
        mvc.perform(post(OWN+"/"+id+"/cancel").with(other).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(OWN+"/"+id+"/cancel").with(student).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post(OWN+"/"+id+"/cancel").with(student).with(csrf())).andExpect(status().isConflict());
        mvc.perform(get(OWN).with(student)).andExpect(jsonPath("$[0].position").value(nullValue()));
    }

    @Test void invalidAndUnknown() throws Exception {
        for (String body : new String[]{"{}", "{\"equipment_id\":1,\"starts_at\":\"x\"}",
            "{\"equipment_id\":4,\"starts_at\":\""+end+"\",\"ends_at\":\""+start+"\"}"})
            mvc.perform(post(OWN).with(student).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(post(OWN+"/999/cancel").with(student).with(csrf())).andExpect(status().isNotFound());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM waitlist_entry",Integer.class));
    }

    @Test void notificationOwnerOnly() throws Exception {
        long id=service.enlist("estudiante",4,start,end);
        db.update("INSERT INTO waitlist_notification(username,equipment_id,waitlist_entry_id,starts_at,ends_at,message) VALUES ('estudiante',4,?,?,?,'Aviso')",id,start,end);
        String path=READ+db.queryForObject("SELECT id FROM waitlist_notification",Long.class)+"/read";
        mvc.perform(post(path).with(other).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post(path).with(student)).andExpect(status().isForbidden());
        mvc.perform(post(path).with(student).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(post(path).with(student).with(csrf())).andExpect(status().isConflict());
        mvc.perform(post(READ+"999/read").with(student).with(csrf())).andExpect(status().isNotFound());
    }

    @Test void adminCannotSkipPriority() throws Exception {
        var admin=user("encargado").roles("ENCARGADO");
        long first=service.enlist("estudiante",4,start,end);
        long second=service.enlist("estudiante2",4,start.plusMinutes(10),end);
        db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=4");
        try {
            mvc.perform(get(ADMIN).with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(first)).andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[0].student_name").value("Ana Torres"))
                .andExpect(jsonPath("$[0].name").value("Generador de funciones"))
                .andExpect(jsonPath("$[1].username").value("estudiante2"));
            String convert=ADMIN+"/"+second+"/convert";
            mvc.perform(post(convert).with(student).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post(convert).with(admin).with(csrf())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message",containsString("prioridad")));
            mvc.perform(post(ADMIN+"/"+first+"/cancel").with(admin).with(csrf())).andExpect(status().isNoContent());
            mvc.perform(post(convert).with(admin).with(csrf())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservation_id").isNumber()).andExpect(jsonPath("$.status").value("CONVERTIDA"));
            assertEquals("Convertido desde lista de espera (entrada #"+second+")",
                db.queryForObject("SELECT reason FROM reservation WHERE username='estudiante2'",String.class));
            assertEquals("encargado",db.queryForObject("SELECT cancelled_by FROM waitlist_entry WHERE id=?",String.class,first));
            mvc.perform(post(convert).with(admin).with(csrf())).andExpect(status().isConflict());
        } finally {
            db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=4");
        }
    }
}
