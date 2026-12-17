package pe.labprestamo;

import java.time.LocalDateTime;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

abstract class QueueIntegration extends WaitlistWebTest {
    final LocalDateTime start=LocalDateTime.now().plusDays(2).withNano(0), end=start.plusHours(1);
    final String owner="estudiante", other="estudiante2", admin="encargado";
    LabService lab;
    @BeforeEach void initQueue() {
        lab=context.getBean(LabService.class);
        db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id IN (1,4)");
    }
    @AfterEach void restoreEquipment() {
        db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=1");
        db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=4");
    }
    void open() { db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=4"); }
    int count(String from) { return db.queryForObject("SELECT COUNT(*) FROM "+from,Integer.class); }
    long join() { return service.enlist(owner,4,start,end); }
}

class WaitlistConcurrencyTest extends QueueIntegration {
    void race(int winners,Runnable left,Runnable right) throws Exception {
        var pool=Executors.newFixedThreadPool(2);
        var barrier=new CyclicBarrier(2);
        var tx=new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        try {
            var results=new java.util.ArrayList<Future<Integer>>();
            for(var action:new Runnable[]{left,right}) results.add(pool.submit(()->{
                try {
                    tx.executeWithoutResult(status->{
                        try { barrier.await(5,TimeUnit.SECONDS); }
                        catch(Exception e) { throw new IllegalStateException(e); }
                        action.run();
                    });
                    return 1;
                } catch(ResponseStatusException e) {
                    assertEquals(409,e.getStatusCode().value());
                    return 0;
                }
            }));
            assertEquals(winners,results.get(0).get(10,TimeUnit.SECONDS)+results.get(1).get(10,TimeUnit.SECONDS));
        } finally { pool.shutdownNow(); }
    }
    @Test void simultaneousPartialOverlap() throws Exception {
        race(2,this::join,()->service.enlist(other,4,start.plusMinutes(15),end.plusHours(1)));
        var queries=context.getBean(WaitlistQueries.class);
        assertEquals(java.util.List.of(1L,2L),queries.all().stream().map(r->r.get("position")).toList());
        db.update("UPDATE waitlist_entry SET created_at=CURRENT_DATE");
        assertEquals(java.util.List.of(1L,2L),queries.all().stream().map(r->r.get("position")).toList());
    }
    void blockedConflict(Runnable action,Runnable beforeUnlock) throws Exception {
        var pool=Executors.newSingleThreadExecutor();
        try(var lock=db.getDataSource().getConnection()) {
            lock.setAutoCommit(false);
            try(var sql=lock.createStatement()) {
                sql.executeQuery("SELECT id FROM equipment WHERE id=4 FOR UPDATE").close();
                var result=pool.submit(()->assertThrows(ResponseStatusException.class,action::run));
                long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                while(count("information_schema.sessions WHERE blocker_id IS NOT NULL")==0) {
                    assertTrue(System.nanoTime()<limit,"No lock contention observed");
                    Thread.sleep(10);
                }
                beforeUnlock.run();
                sql.executeUpdate("UPDATE equipment SET state='OPERATIVO' WHERE id=4");
                lock.commit();
                assertEquals(409,result.get(5,TimeUnit.SECONDS).getStatusCode().value());
            } finally { lock.rollback(); }
        } finally { pool.shutdownNow(); }
    }
    @Test void availabilityAfterLock() throws Exception {
        blockedConflict(this::join,()->{});
        assertEquals(0,count("waitlist_entry"));
    }
    @Test void expiredDuringLock() throws Exception {
        var soon=LocalDateTime.now().plusNanos(450_000_000);
        long id=service.enlist(owner,4,soon,end);
        blockedConflict(()->service.convert(id,admin),()->{
            while(LocalDateTime.now().isBefore(soon)) java.util.concurrent.locks.LockSupport.parkNanos(5_000_000);
        });
        assertEquals(0,count("reservation"));
    }
    @Test void fifthAcrossEquipment() throws Exception {
        for(int i=1;i<=4;i++) service.enlist(owner,4,start.plusHours(i),end.plusHours(i));
        race(1,this::join,()->service.enlist(owner,1,start,end));
        assertEquals(5,count("waitlist_entry WHERE status='ACTIVA'"));
        assertEquals(5,count("audit_event"));
    }
    @Test void duplicateAndRead() throws Exception {
        race(1,this::join,this::join);
        assertEquals(1,count("waitlist_entry"));
        open();
        Runnable notify=()->context.getBean(WaitlistNotifier.class).reevaluateAll(4);
        race(2,notify,notify);
        long id=db.queryForObject("SELECT id FROM waitlist_notification",Long.class);
        Runnable read=()->service.markRead(id,owner);
        race(1,read,read);
        assertEquals(1,count("waitlist_notification WHERE read_at IS NOT NULL"));
    }
    @Test void twoConversions() throws Exception {
        long id=join(), next=service.enlist(other,4,start,end);
        open();
        race(1,()->service.convert(id,admin),()->service.convert(next,admin));
        assertEquals(1,count("reservation r JOIN waitlist_entry w ON w.reservation_id=r.id WHERE w.id="+id));
        assertEquals(1,count("reservation"));
    }
    @Test void cancelOrConvert() throws Exception {
        long id=join();
        open();
        race(1,()->service.convert(id,admin),()->service.cancelByAdmin(id,admin));
        assertEquals(1,count("waitlist_entry WHERE status IN ('CANCELADA','CONVERTIDA')"));
        assertEquals(count("waitlist_entry WHERE reservation_id IS NOT NULL"),count("reservation"));
    }
    @Test void directOrConvert() throws Exception {
        long id=join();
        open();
        race(1,()->service.convert(id,admin),()->lab.reserve(other,4,start,end,"Directa"));
        assertEquals(1,count("reservation"));
        assertEquals(count("reservation WHERE username='estudiante'"),count("waitlist_entry WHERE reservation_id IS NOT NULL"));
    }
    @Test void disjoint() throws Exception {
        long a=join(), b=service.enlist(other,4,end,end.plusHours(1));
        open();
        race(2,()->service.convert(a,admin),()->service.convert(b,admin));
        assertEquals(2,count("reservation"));
    }
}
