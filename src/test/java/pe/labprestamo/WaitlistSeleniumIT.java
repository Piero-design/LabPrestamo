package pe.labprestamo;

import java.time.*;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.*;
import org.openqa.selenium.support.ui.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class WaitlistSeleniumIT {
    ConfigurableApplicationContext app;
    JdbcTemplate db;
    ChromeDriver browser;
    String base;
    LocalDateTime start=LocalDateTime.now().plusDays(2).withSecond(0).withNano(0), end=start.plusHours(1);

    @BeforeAll void startApp() {
        app=SpringApplication.run(Application.class,"--server.port=0",
            "--spring.datasource.url=jdbc:h2:mem:waitlistBrowser","--spring.datasource.password=");
        db=app.getBean(JdbcTemplate.class);
        base="http://127.0.0.1:"+app.getEnvironment().getProperty("local.server.port");
    }

    @AfterAll void stop() { if(app!=null) app.close(); }

    @BeforeEach void reset() {
        for(String table:new String[]{"waitlist_notification","waitlist_entry","reservation","audit_event"})
            db.update("DELETE FROM "+table);
        db.update("UPDATE equipment SET state='MANTENIMIENTO' WHERE id=4");
        browser=newBrowser();
    }

    ChromeDriver newBrowser() {
        var options=new ChromeOptions();
        options.setBrowserVersion("stable");
        options.addArguments("--headless=new","--window-size=1440,1000","--lang=es-PE");
        return new ChromeDriver(options);
    }

    @AfterEach void close() { if(browser!=null) browser.quit(); }
    WebDriverWait waitFor() { return new WebDriverWait(browser,Duration.ofSeconds(12)); }
    WebElement visible(String css) {
        return waitFor().until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
    }
    void click(String css) {
        var button=waitFor().until(ExpectedConditions.elementToBeClickable(By.cssSelector(css)));
        browser.executeScript("arguments[0].scrollIntoView({block:'center'});arguments[0].click()",button);
    }
    void text(String css,String value) {
        waitFor().withMessage(()->"Vista: "+browser.findElement(By.cssSelector("body")).getText()
            +" Aviso: "+browser.findElement(By.id("notice")).getDomProperty("textContent"))
            .until(ExpectedConditions.textToBePresentInElementLocated(By.cssSelector(css),value));
    }
    void login(String name,String password) {
        browser.get(base);
        visible("#login-form [name=username]").sendKeys(name);
        visible("#login-form [name=password]").sendKeys(password);
        click("#login-form button");
        visible(".card");
    }
    void search() {
        var format=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
        browser.executeScript("const f=document.querySelector('#availability');f.elements.start.value=arguments[0];f.elements.end.value=arguments[1]",
            start.format(format),end.format(format));
        click("#availability button");
        visible("[data-join='4']");
    }

    @Test void studentHistoryAndRead() {
        login("estudiante","Estudiante123!");
        search();
        assertTrue(visible("[data-reserve='1']").isEnabled());
        text("#equipment-cards","0 en espera");
        click("[data-join='4']");
        text("#equipment-cards","1 en espera");
        click("[data-view=waitlist]");
        text("#waitlist-rows","Turno 1");
        db.update("""
            INSERT INTO waitlist_notification(username,equipment_id,waitlist_entry_id,starts_at,ends_at,message)
            SELECT username,equipment_id,id,starts_at,ends_at,'Aviso de prueba' FROM waitlist_entry
            """);
        click("[data-view=alerts]");
        text("#alerts-list","Aviso de prueba");
        click("[data-read]");
        text("#alerts-list","No tienes alertas");
        click("[data-view=waitlist]");
        click("[data-wait-cancel]");
        text("#waitlist-rows","CANCELADA");
        assertTrue(browser.findElements(By.cssSelector("[data-wait-cancel]")).isEmpty());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM waitlist_notification WHERE read_at IS NULL",Integer.class));
    }

    @Test void staleAvailability() {
        login("estudiante","Estudiante123!");
        search();
        var student=browser;
        browser=newBrowser();
        try {
            login("encargado","Encargado123!");
            click("[data-view=equipment]");
            click("[data-edit='4']");
            new Select(visible("#modal-form select")).selectByVisibleText("OPERATIVO");
            click("#modal-form button[type=submit]");
            text("#notice","Operación guardada");
        } finally {
            browser.quit();
            browser=student;
        }
        click("[data-join='4']");
        text("#notice","disponible");
        waitFor().until(ExpectedConditions.elementToBeClickable(By.cssSelector("[data-reserve='4']")));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM waitlist_entry",Integer.class));
    }

    @Test void administrativeLifecycle() {
        var service=app.getBean(WaitlistService.class);
        long first=service.enlist("estudiante",4,start,end);
        long second=service.enlist("estudiante2",4,start.plusMinutes(15),end);
        long stale=service.enlist("estudiante",4,end,end.plusHours(1));
        db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=4");
        login("encargado","Encargado123!");
        click("[data-view=waitlist]");
        text("#waitlist-rows","Luis Pérez");
        text("#waitlist-rows","Ana Torres");
        assertFits();
        click("[data-convert='"+second+"']");
        text("#notice","prioridad");
        text("#waitlist-rows","Turno 2");
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM reservation",Integer.class));

        var manager=browser;
        browser=newBrowser();
        try {
            login("estudiante","Estudiante123!");
            click("[data-view=waitlist]");
            text("#waitlist-rows","Turno 1");
            assertFalse(visible("#waitlist-rows").getText().contains("Luis"));
            assertTrue(browser.findElements(By.cssSelector("[data-convert],.wait-owner")).isEmpty());
            click("[data-wait-cancel='"+stale+"']");
            text("[data-entry='"+stale+"']","CANCELADA");
        } finally {
            browser.quit();
            browser=manager;
        }
        click("[data-convert='"+stale+"']");
        text("#notice","ya no está activa");
        text("[data-entry='"+stale+"']","CANCELADA");
        browser.executeCdpCommand("Emulation.setDeviceMetricsOverride",java.util.Map.of(
            "width",390,"height",844,"mobile",true,"deviceScaleFactor",1));
        assertFits();
        click("[data-wait-cancel='"+first+"']");
        text("[data-entry='"+first+"']","CANCELADA");
        text("[data-entry='"+second+"']","Turno 1");
        assertEquals("estudiante2",db.queryForObject("SELECT username FROM waitlist_notification",String.class));
        click("[data-convert='"+second+"']");
        text("[data-entry='"+second+"']","CONVERTIDA");
        assertTrue(browser.findElements(By.cssSelector(".wait-entry button")).isEmpty());
        assertEquals("estudiante2",db.queryForObject("SELECT username FROM reservation WHERE status='PENDIENTE'",String.class));
        click("#logout");
        visible("#login-form");
        assertTrue(browser.findElements(By.cssSelector(".wait-owner")).isEmpty());
    }

    @Test void overdueReturnThroughConversion() {
        db.update("UPDATE equipment SET state='OPERATIVO' WHERE id=4");
        db.update("""
            INSERT INTO reservation(equipment_id,username,starts_at,ends_at,reason,status,delivered_at)
            VALUES (4,'estudiante2',?,?, 'Clase','PRESTADO',?)
            """,start.minusDays(3),end.minusDays(3),start.minusDays(3));
        login("estudiante","Estudiante123!");
        search();
        click("[data-join='4']");
        text("#equipment-cards","1 en espera");
        var student=browser;
        browser=newBrowser();
        try {
            login("encargado","Encargado123!");
            click("[data-view=manage]");
            click("[data-action=return]");
            visible("#modal-form textarea").sendKeys("Conforme");
            click("#modal-form button[type=submit]");
            text("#all-reservations","DEVUELTO");
            var manager=browser;
            try {
                browser=student;
                click("[data-view=alerts]");
                text("#alerts-list","Es tu turno");
                click("[data-read]");
                text("#alerts-list","No tienes alertas");
            } finally { browser=manager; }
            click("[data-view=waitlist]");
            click("[data-convert]");
            text("#waitlist-rows","CONVERTIDA");
        } finally {
            browser.quit();
            browser=student;
        }
        click("[data-view=mine]");
        text("#my-reservations","PENDIENTE");
        assertEquals("estudiante",db.queryForObject("""
            SELECT r.username FROM reservation r JOIN waitlist_entry w ON w.reservation_id=r.id
            JOIN waitlist_notification n ON n.waitlist_entry_id=w.id WHERE n.read_at IS NOT NULL
            """,String.class));
    }

    void assertFits() {
        assertEquals(true,browser.executeScript("""
            return [...document.querySelectorAll('.wait-entry,.wait-entry button,.wait-owner')].every(el=>{
                const rect=el.getBoundingClientRect();
                return rect.width>0 && rect.left>=0 && rect.right<=window.innerWidth+1 && el.scrollWidth<=el.clientWidth+1;
            });
            """));
    }
}
