package pe.labprestamo;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validates: AC-5.2, AC-6.1, AC-6.2, AC-6.6, AC-6.8, AC-11.1, AC-12.6
 * Tests integration of real releases (cancellations, rejections, returns) and equipment reactivation
 * with the waitlist notifier.
 */
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:release","spring.datasource.password="})
@ActiveProfiles("test")
class WaitlistReleaseTest {

    @Autowired private JdbcTemplate db;
    @Autowired private LabService lab;
    @Autowired private WaitlistService waitlist;
    @Autowired private PlanningService planning;

    private long equipmentId;
    private String student1 = "student1";
    private String student2 = "student2";
    private String manager = "manager";

    @BeforeEach
    void setup() {
        db.update("DELETE FROM waitlist_notification");
        db.update("DELETE FROM waitlist_entry");
        db.update("DELETE FROM renewal_request");
        db.update("DELETE FROM reservation");
        db.update("DELETE FROM maintenance_ticket");
        db.update("DELETE FROM equipment");
        db.update("DELETE FROM app_user");

        db.update("INSERT INTO app_user VALUES (?,?,?,?)", student1, "pass", "Student One", "ESTUDIANTE");
        db.update("INSERT INTO app_user VALUES (?,?,?,?)", student2, "pass", "Student Two", "ESTUDIANTE");
        db.update("INSERT INTO app_user VALUES (?,?,?,?)", manager, "pass", "Manager", "ENCARGADO");

        equipmentId = db.queryForObject(
            "SELECT id FROM FINAL TABLE (INSERT INTO equipment(code,name,category,state) VALUES ('E1','Equipment','Category','OPERATIVO'))",
            Long.class
        );
    }

    @AfterEach
    void cleanup() {
        db.update("DELETE FROM waitlist_notification");
        db.update("DELETE FROM waitlist_entry");
        db.update("DELETE FROM renewal_request");
        db.update("DELETE FROM reservation");
        db.update("DELETE FROM maintenance_ticket");
        db.update("DELETE FROM equipment");
        db.update("DELETE FROM app_user");
    }

    @Test
    @Transactional
    void cancellationNotifiesWaitlist() {
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);

        // Create blocking reservation
        lab.reserve(student1, equipmentId, start, end, "Initial reservation");
        long reservationId = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist
        waitlist.enlist(student2, equipmentId, start, end);

        // Cancel reservation
        lab.transition(reservationId, "cancel", student1, false, null, false);

        // Verify notification was created
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Cancellation should notify waitlist");
    }

    @Test
    @Transactional
    void rejectionNotifiesWaitlist() {
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);

        // Create pending reservation
        lab.reserve(student1, equipmentId, start, end, "Pending reservation");
        long reservationId = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist
        waitlist.enlist(student2, equipmentId, start, end);

        // Reject reservation
        lab.transition(reservationId, "reject", manager, true, "Rejected", false);

        // Verify notification was created
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Rejection should notify waitlist");
    }

    @Test
    @Transactional
    void punctualReturnNotifiesOverlapping() {
        var start = LocalDateTime.now().minusHours(1);
        var end = start.plusHours(2);

        // Create loan directly in DB (bypass validation for past start time)
        db.update("""
            INSERT INTO reservation(equipment_id,username,starts_at,ends_at,reason,status,delivered_at,delivered_by,initial_condition)
            VALUES (?,?,?,?,?,'PRESTADO',?,?,'Good condition')
            """, equipmentId, student1, start, end, "Loan", start, manager);
        long reservationId = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist for overlapping interval
        var waitStart = end.minusMinutes(30);
        var waitEnd = end.plusHours(1);
        waitlist.enlist(student2, equipmentId, waitStart, waitEnd);

        // Return on time
        lab.transition(reservationId, "return", manager, true, "Good condition", false);

        // Verify notification was created
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Punctual return should notify overlapping entries");
    }

    @Test
    @Transactional
    void overdueReturnNotifiesAll() {
        var start = LocalDateTime.now().minusHours(3);
        var end = start.plusHours(1); // Overdue

        // Create overdue loan directly in DB
        db.update("""
            INSERT INTO reservation(equipment_id,username,starts_at,ends_at,reason,status,delivered_at,delivered_by,initial_condition)
            VALUES (?,?,?,?,?,'PRESTADO',?,?,'Good condition')
            """, equipmentId, student1, start, end, "Loan", start, manager);
        long reservationId = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist for future interval (not overlapping with original loan)
        var futureStart = LocalDateTime.now().plusDays(1);
        var futureEnd = futureStart.plusHours(2);
        waitlist.enlist(student2, equipmentId, futureStart, futureEnd);

        // Return overdue
        lab.transition(reservationId, "return", manager, true, "Good condition", false);

        // Verify notification was created even though intervals don't overlap
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Overdue return should notify all active entries");
    }

    @Test
    @Transactional
    void damagedReturnDoesNotNotify() {
        var start = LocalDateTime.now().minusHours(1);
        var end = start.plusHours(2);

        // Create loan directly in DB (bypass validation for past start time)
        db.update("""
            INSERT INTO reservation(equipment_id,username,starts_at,ends_at,reason,status,delivered_at,delivered_by,initial_condition)
            VALUES (?,?,?,?,?,'PRESTADO',?,?,'Good condition')
            """, equipmentId, student1, start, end, "Loan", start, manager);
        long reservationId = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist for overlapping interval
        var waitStart = end.minusMinutes(30);
        var waitEnd = end.plusHours(1);
        waitlist.enlist(student2, equipmentId, waitStart, waitEnd);

        // Return with damage
        lab.transition(reservationId, "return", manager, true, "Damaged", true);

        // Verify no notification (equipment is now in maintenance)
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(0, notifications, "Damaged return should not notify (equipment goes to maintenance)");

        // Verify equipment is in maintenance
        String state = db.queryForObject(
            "SELECT state FROM equipment WHERE id=?",
            String.class, equipmentId
        );
        assertEquals("MANTENIMIENTO", state);
    }

    @Test
    @Transactional
    void resolvingIncidentReactivatesAndNotifies() {
        // Put equipment in maintenance
        lab.createMaintenance(student1, equipmentId, "Broken", "Description", "ALTA");

        // Student2 joins waitlist while in maintenance
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);
        waitlist.enlist(student2, equipmentId, start, end);

        // Resolve incident
        long ticketId = db.queryForObject("SELECT id FROM maintenance_ticket", Long.class);
        lab.updateMaintenance(ticketId, manager, "RESUELTO", "Fixed");

        // Verify equipment is operational
        String state = db.queryForObject(
            "SELECT state FROM equipment WHERE id=?",
            String.class, equipmentId
        );
        assertEquals("OPERATIVO", state);

        // Verify notification was created
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Resolving last incident should notify all active entries");
    }

    @Test
    @Transactional
    void saveEquipmentReactivationNotifies() {
        // Put equipment in maintenance manually
        db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=?", equipmentId);

        // Student joins waitlist
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);
        waitlist.enlist(student2, equipmentId, start, end);

        // Reactivate via saveEquipment
        lab.saveEquipment(equipmentId, "E1", "Equipment", "Category", "OPERATIVO");

        // Verify notification was created
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Manual reactivation should notify all active entries");
    }

    @Test
    @Transactional
    void planningServiceDelegationDoesNotDuplicate() {
        // Put equipment in maintenance
        db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=?", equipmentId);

        // Student joins waitlist
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);
        waitlist.enlist(student2, equipmentId, start, end);

        // Reactivate via PlanningService (which delegates to LabService)
        planning.saveEquipment(equipmentId, "E1", "Equipment", "Category", "OPERATIVO", "Lab", "123");

        // Verify only one notification (no duplication)
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "PlanningService delegation should not duplicate notifications");
    }

    @Test
    @Transactional
    void noDuplicateNotificationsForSameEntry() {
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);

        // Create two reservations
        lab.reserve(student1, equipmentId, start, end, "First");
        long res1 = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        lab.reserve(student1, equipmentId, end, end.plusHours(1), "Second");
        long res2 = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist for interval covering both
        waitlist.enlist(student2, equipmentId, start, end.plusHours(1));

        // Cancel both reservations
        lab.transition(res1, "cancel", student1, false, null, false);
        lab.transition(res2, "cancel", student1, false, null, false);

        // Verify only one notification despite two releases
        int notifications = db.queryForObject(
            "SELECT COUNT(*) FROM waitlist_notification WHERE username=?",
            Integer.class, student2
        );
        assertEquals(1, notifications, "Should create max one notification per entry (AC-6.6)");
    }

    @Test
    @Transactional
    void notificationsAppearInAlerts() {
        var start = LocalDateTime.now().plusDays(1);
        var end = start.plusHours(2);

        // Create and cancel reservation
        lab.reserve(student1, equipmentId, start, end, "Reservation");
        long reservationId = db.queryForObject(
            "SELECT id FROM reservation WHERE username=? ORDER BY id DESC LIMIT 1",
            Long.class, student1
        );

        // Student2 joins waitlist
        waitlist.enlist(student2, equipmentId, start, end);

        // Cancel reservation (triggers notification)
        lab.transition(reservationId, "cancel", student1, false, null, false);

        // Verify notification appears in alerts
        var alerts = planning.alerts(student2);
        long waitlistAlerts = alerts.stream()
            .filter(a -> "LISTA_ESPERA".equals(a.get("kind")))
            .count();

        assertEquals(1, waitlistAlerts, "Waitlist notifications should appear in alerts (AC-11.1)");
    }

    @Test
    void noCircularDependencies() {
        // This test verifies that Spring context loads without circular dependency errors
        assertNotNull(lab, "LabService should be injected");
        assertNotNull(waitlist, "WaitlistService should be injected");
        assertNotNull(planning, "PlanningService should be injected");
    }
}
