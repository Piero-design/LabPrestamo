package pe.labprestamo;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class MaintenanceSqlTest {
 SingleConnectionDataSource ds; JdbcTemplate db; LabService service;
 @BeforeEach void setup() {
  ds=new SingleConnectionDataSource("jdbc:h2:mem:"+UUID.randomUUID(),"sa","",true);
  new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(ds);
  db=new JdbcTemplate(ds);service=new LabService(db,new AvailabilityPolicy(db),null);
  db.update("INSERT INTO app_user VALUES ('ana','test','Ana','ESTUDIANTE')");
  db.update("INSERT INTO equipment(id,code,name,category,state) VALUES (1,'E1','Equipo','Medicion','OPERATIVO')");
 }
 @AfterEach void close(){ds.destroy();}
 long create(){service.createMaintenance("ana",1," Falla "," No enciende ","ALTA");return db.queryForObject("SELECT id FROM maintenance_ticket",Long.class);}
 String state(){return db.queryForObject("SELECT state FROM equipment WHERE id=1",String.class);}
 @Test void createRecordsIncidentAndAudit(){create();assertEquals("MANTENIMIENTO",state());assertEquals("Falla",service.maintenanceTickets().get(0).get("TITLE"));assertEquals("CREAR_INCIDENCIA",service.auditEvents().get(0).get("ACTION"));}
 @Test void duplicateRejected(){create();assertEquals(409,assertThrows(ResponseStatusException.class,()->create()).getStatusCode().value());assertEquals(1,service.maintenanceTickets().size());}
 @Test void invalidPriority(){assertEquals(400,assertThrows(ResponseStatusException.class,()->service.createMaintenance("ana",1,"Falla","Detalle",null)).getStatusCode().value());assertEquals("OPERATIVO",state());}
 @Test void lifecycle(){long id=create();service.updateMaintenance(id,"ana","EN_PROCESO","");assertEquals("MANTENIMIENTO",state());service.updateMaintenance(id,"ana","RESUELTO","Reparado");assertEquals("OPERATIVO",state());var t=service.maintenanceTickets().get(0);assertEquals("Reparado",t.get("RESOLUTION"));assertNotNull(t.get("CLOSED_AT"));assertEquals(3,service.auditEvents().size());}
 @Test void resolutionRequired(){long id=create();assertThrows(ResponseStatusException.class,()->service.updateMaintenance(id,"ana","RESUELTO"," "));assertEquals("MANTENIMIENTO",state());}
 @Test void invalidStatus(){long id=create();assertEquals(400,assertThrows(ResponseStatusException.class,()->service.updateMaintenance(id,"ana",null,"")).getStatusCode().value());}
 @Test void resolvedCannotReopen(){long id=create();service.updateMaintenance(id,"ana","RESUELTO","Reparado");assertEquals(409,assertThrows(ResponseStatusException.class,()->service.updateMaintenance(id,"ana","ABIERTO","")).getStatusCode().value());assertEquals("RESUELTO",service.maintenanceTickets().get(0).get("STATUS"));}
 @Test void dashboardReflectsMaintenance(){create();var d=service.dashboard();assertEquals(1,d.get("equipmentTotal"));assertEquals(1,d.get("equipmentMaintenance"));assertEquals(0,d.get("equipmentOperational"));assertEquals(1,d.get("openIncidents"));assertEquals(0,d.get("activeLoans"));}
}
