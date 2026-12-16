package pe.labprestamo;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistSchemaTest {
    @Test void repeatableSchema() {
        try (var ds = new SingleConnectionDataSource("jdbc:h2:mem:"+UUID.randomUUID(),"sa","",true)) {
            var schema = new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
            schema.execute(ds);
            var db = new JdbcTemplate(ds);
            String columns = "SELECT table_name,column_name,data_type,is_nullable FROM information_schema.columns "+
                "WHERE table_schema='PUBLIC' AND table_name NOT LIKE 'WAITLIST%' ORDER BY table_name,ordinal_position";
            var before = db.queryForList(columns);
            assertEquals(6, before.stream().map(r -> r.get("TABLE_NAME")).distinct().count());
            db.update("INSERT INTO app_user VALUES('a','x','Ana','ESTUDIANTE')");
            db.update("INSERT INTO equipment(code,name,category,state) VALUES('E','Equipo','C','OPERATIVO')");
            String add = "INSERT INTO waitlist_entry(username,equipment_id,starts_at,ends_at,status) VALUES('a',?,CURRENT_DATE,DATEADD(DAY,?,CURRENT_DATE),?)";
            db.update(add,1,1,"ACTIVA");
            String notify = "INSERT INTO waitlist_notification(username,waitlist_entry_id,equipment_id,starts_at,ends_at,message) VALUES('a',?,1,CURRENT_DATE,CURRENT_DATE+1,'Aviso')";
            db.update(notify,1);
            schema.execute(ds);
            assertEquals(before,db.queryForList(columns));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM waitlist_notification n JOIN waitlist_entry w ON n.waitlist_entry_id=w.id JOIN equipment e ON e.id=w.equipment_id JOIN app_user u ON u.username=w.username WHERE n.read_at IS NULL AND n.created_at IS NOT NULL",Integer.class));
            assertThrows(DataIntegrityViolationException.class,()->db.update(add,99,1,"ACTIVA"));
            assertThrows(DataIntegrityViolationException.class,()->db.update(add,1,0,"ACTIVA"));
            assertThrows(DataIntegrityViolationException.class,()->db.update(add,1,1,"OTRA"));
            assertThrows(DataIntegrityViolationException.class,()->db.update(notify,99));
            assertThrows(DataIntegrityViolationException.class,()->db.update("UPDATE waitlist_entry SET reservation_id=99"));
            Map.of("IDX_WAITLIST_EQUIPMENT","EQUIPMENT_ID,STATUS,STARTS_AT,ENDS_AT",
                   "IDX_WAITLIST_USER","USERNAME,STATUS","IDX_WAITLIST_NOTIF_USER","USERNAME,READ_AT")
               .forEach((index,names)->assertEquals(names,String.join(",",db.queryForList(
                   "SELECT column_name FROM information_schema.index_columns WHERE index_name=? ORDER BY ordinal_position",String.class,index))));
        }
    }
}
