package pe.labprestamo;

import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@TestExecutionListeners(DependencyInjectionTestExecutionListener.class)
@SpringJUnitConfig(WaitlistDbTest.Config.class)
abstract class WaitlistDbTest {
    // Registered explicitly by @SpringJUnitConfig. Keep this data source out of application scans.
    @EnableTransactionManagement
    @Import({WaitlistNotifier.class,WaitlistService.class,LabService.class,AvailabilityPolicy.class,WaitlistQueries.class})
    static class Config {
        @Bean(destroyMethod="close") HikariDataSource dataSource() {
            var ds = new HikariDataSource();
            ds.setJdbcUrl("jdbc:h2:mem:"+java.util.UUID.randomUUID());
            new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(ds);
            return ds;
        }
        @Bean JdbcTemplate jdbc(DataSource source) { return new JdbcTemplate(source); }
        @Bean DataSourceTransactionManager transactions(DataSource source) {
            return new DataSourceTransactionManager(source);
        }
    }

    @Autowired JdbcTemplate db;
    @Autowired WaitlistService service;
    @Autowired WaitlistQueries queries;
    LocalDateTime start=LocalDateTime.now().plusDays(1).withNano(0), end=start.plusHours(1);

    @BeforeEach void reset() {
        for (String table : new String[]{"waitlist_notification","waitlist_entry","reservation","audit_event","equipment","app_user"})
            db.update("DELETE FROM "+table);
        db.update("INSERT INTO app_user VALUES ('a','x','Ana','ESTUDIANTE'),('b','x','B','ESTUDIANTE'),('c','x','C','ESTUDIANTE'),('admin','x','Admin','ENCARGADO')");
        db.update("INSERT INTO equipment(id,code,name,category,state) VALUES (1,'E','Equipo','C','MANTENIMIENTO'),(2,'F','Otro','C','MANTENIMIENTO')");
    }

    void release() { db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=1"); }

    String error(int code,Executable call) {
        var ex=assertThrows(ResponseStatusException.class,call);
        assertEquals(code,ex.getStatusCode().value());
        return ex.getReason();
    }

    int count(String table) { return db.queryForObject("SELECT COUNT(*) FROM "+table,Integer.class); }
}

class WaitlistServiceTest extends WaitlistDbTest {
    @Test void rejectedWithoutWriting() {
        error(400,()->service.enlist("a",1,null,end));
        error(400,()->service.enlist("a",1,start,start));
        error(400,()->service.enlist("a",1,LocalDateTime.now(),end));
        error(404,()->service.enlist("a",99,start,end));
        release();
        assertTrue(error(409,()->service.enlist("a",1,start,end)).contains("disponible"));
        assertEquals(0,count("waitlist_entry"));
        assertEquals(0,count("audit_event"));
    }

    @Test void maintenanceDuplicateLimitAndHistory() {
        long id=service.enlist("a",1,start,end);
        assertEquals("Inscripción duplicada",error(409,()->service.enlist("a",1,start,end)));
        for (String terminal : new String[]{"CANCELADA","CONVERTIDA"}) {
            db.update("UPDATE waitlist_entry SET status=? WHERE status='ACTIVA'",terminal);
            service.enlist("a",1,start,end);
        }
        for(int i=1;i<=4;i++) service.enlist("a",2,start,end.plusHours(i));
        assertEquals("Has alcanzado el límite de 5 entradas activas en la lista de espera",
            error(409,()->service.enlist("a",1,start,end.plusMinutes(1))));
        assertEquals(7,count("waitlist_entry"));
        assertEquals(7,count("audit_event"));
        assertEquals(0,count("waitlist_notification"));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM audit_event WHERE entity_type='LISTA_ESPERA' AND entity_id=? AND username='a' AND action='CREAR_LISTA_ESPERA' AND detail IS NOT NULL",Integer.class,""+id));
    }

    @Test void occupiedAndAtomicAudit() {
        release();
        db.update("INSERT INTO reservation(username,equipment_id,starts_at,ends_at,status,reason) VALUES('a',1,?,?,'PENDIENTE','Prueba')",start,end);
        service.enlist("b",1,start,end);
        assertEquals("ACTIVA",queries.history("b").get(0).get("status"));
        db.execute("ALTER TABLE audit_event ADD CONSTRAINT fail_audit CHECK(username<>'c')");
        try {
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->service.enlist("c",1,start,end));
            assertEquals(1,count("waitlist_entry"));
        } finally {
            db.execute("ALTER TABLE audit_event DROP CONSTRAINT fail_audit");
        }
    }
}
