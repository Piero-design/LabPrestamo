package pe.labprestamo;

import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistPerformanceIT {
    String base;
    final ObjectMapper json=new ObjectMapper();
    final StringBuilder report=new StringBuilder("# Rendimiento local\n\n");
    HttpClient login(String name,String password) throws Exception {
        var client=HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var csrf=json.readTree(get(client,"/csrf"));
        var login=HttpRequest.newBuilder(URI.create(base+"/login"))
            .header("Content-Type","application/x-www-form-urlencoded")
            .header(csrf.get("header").asString(),csrf.get("token").asString())
            .POST(HttpRequest.BodyPublishers.ofString("username="+name+"&password="+password)).build();
        assertEquals(204,client.send(login,HttpResponse.BodyHandlers.discarding()).statusCode());
        return client;
    }
    byte[] get(HttpClient client,String path) throws Exception {
        var request=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(10)).build();
        var result=client.send(request,HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200,result.statusCode());
        return result.body();
    }
    double measure(HttpClient client,String path,int rows) throws Exception {
        var times=new ArrayList<Double>();
        for(int i=-5;i<30;i++) {
            long start=System.nanoTime();
            var bytes=get(client,path);
            double ms=(System.nanoTime()-start)/1e6;
            if(i>=0) times.add(ms);
            assertEquals(rows,json.readTree(bytes).size());
        }
        double max=Collections.max(times);
        report.append("## GET /api").append(path).append("\n\nMáximo de ").append(max)
            .append(" ms. Muestras en ms\n\n").append(times).append("\n\n");
        return max;
    }
    @Test void localHttp(@TempDir Path dir) throws Exception {
        try(var app=SpringApplication.run(Application.class,"--server.port=0",
            "--spring.datasource.url=jdbc:h2:file:"+dir.resolve("bench"),"--spring.datasource.password=")) {
            base="http://127.0.0.1:"+app.getEnvironment().getProperty("local.server.port")+"/api";
            var db=app.getBean(JdbcTemplate.class);
            assertNotNull(db.queryForObject("CALL DATABASE_PATH()",String.class),"H2 must be file-backed");
            db.update("INSERT INTO app_user SELECT 'u'||x,'x','Usuario '||x,'ESTUDIANTE' FROM SYSTEM_RANGE(1,199)");
            db.update("""
                INSERT INTO waitlist_entry(username,equipment_id,starts_at,ends_at,status)
                SELECT CASE WHEN x<=5 THEN 'estudiante' ELSE 'u'||CAST(FLOOR((x-1)/5.0) AS INT) END,
                4,DATEADD(HOUR,24+MOD(x,50),CURRENT_TIMESTAMP),DATEADD(HOUR,25+MOD(x,50),CURRENT_TIMESTAMP),'ACTIVA'
                FROM SYSTEM_RANGE(1,1000)
                """);
            var student=login("estudiante","Estudiante123!");
            var manager=login("encargado","Encargado123!");
            report.append(LocalDateTime.now()).append(" · ").append(System.getProperty("os.name"))
                .append(" · ").append(System.getProperty("os.arch")).append(" · Java ").append(System.getProperty("java.version"))
                .append(" · H2 en archivo. HTTP local, 5 calentamientos y 30 lecturas por ruta. Un cliente por vista, 200 titulares con cinco entradas activas cada uno.\n\n");
            double own=measure(student,"/waitlist/entries",5);
            double all=measure(manager,"/admin/waitlist/entries",1000);
            var day=LocalDateTime.now().plusDays(4);
            app.getBean(LabService.class).reserve("estudiante",1,day,day.plusHours(1),"Medición");
            var service=app.getBean(WaitlistService.class);
            var pool=Executors.newSingleThreadExecutor();
            var ready=new CountDownLatch(1);
            var stop=new java.util.concurrent.atomic.AtomicBoolean();
            var worker=pool.submit(()->{
                int cycles=0;
                var start=LocalDateTime.now().plusDays(10);
                do {
                    long id=service.enlist("estudiante2",4,start,start.plusHours(1));
                    app.getBean(WaitlistQueries.class).history("estudiante2");
                    service.cancelByStudent(id,"estudiante2");
                    cycles++;
                    ready.countDown();
                } while(!stop.get());
                return cycles;
            });
            double reservations;
            try {
                assertTrue(ready.await(10,TimeUnit.SECONDS));
                reservations=measure(student,"/reservations",1);
            } finally { stop.set(true); pool.shutdown(); }
            report.append("G08 no aporta referencia ni perfil reproducible. Se aplica el umbral alternativo de 200 ms con un trabajador concurrente que completó ")
                .append(worker.get(15,TimeUnit.SECONDS)).append(" ciclos de alta, consulta y baja.\n");
            Files.writeString(Path.of("target/rendimiento.md"),report);
            assertTrue(own<500 && all<500 && reservations<=200,report::toString);
        }
    }
}
