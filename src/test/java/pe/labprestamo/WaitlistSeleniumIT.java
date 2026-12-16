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
}
