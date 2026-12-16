package pe.labprestamo;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:waitlistWeb","spring.datasource.password="})
@TestExecutionListeners(DependencyInjectionTestExecutionListener.class)
abstract class WaitlistWebTest {
    static final String OWN="/api/waitlist/entries", ADMIN="/api/admin/waitlist/entries";
    static final String READ="/api/waitlist/notifications/";
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate db;
    @Autowired WaitlistService service;
    MockMvc mvc;

    @BeforeEach void setupWeb() {
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        for (String table : new String[]{"waitlist_notification","waitlist_entry","reservation","audit_event"})
            db.update("DELETE FROM "+table);
    }
}

class WaitlistSecurityTest extends WaitlistWebTest {
    @Test void publicAndAnonymous() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        for (var path : new String[]{OWN,ADMIN,"/api/alerts","/api/equipment"})
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @Test void csrfAndRoles() throws Exception {
        for (var path : new String[]{OWN,OWN+"/1/cancel",READ+"1/read",ADMIN+"/1/convert",ADMIN+"/1/cancel"}) {
            var admin=path.startsWith(ADMIN);
            var allowed=admin?"ENCARGADO":"ESTUDIANTE";
            var denied=admin?"ESTUDIANTE":"ENCARGADO";
            mvc.perform(post(path)).andExpect(status().isUnauthorized());
            mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post(path).with(user("u").roles(allowed))).andExpect(status().isForbidden());
            mvc.perform(post(path).with(user("u").roles(allowed)).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
            mvc.perform(post(path).with(user("u").roles(denied)).with(csrf())).andExpect(status().isForbidden());
        }
        mvc.perform(get(OWN).with(user("encargado").roles("ENCARGADO"))).andExpect(status().isForbidden());
        mvc.perform(get(ADMIN).with(user("estudiante").roles("ESTUDIANTE"))).andExpect(status().isForbidden());
    }
}
