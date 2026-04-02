package es.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

class BackendApplicationTests {

    private BackendApplication app;

    @BeforeEach
    void setUp() {
        app = new BackendApplication();
    }

    @Test
    void contextLoads() {
        assertNotNull(app, "A aplicação deve inicializar corretamente");
    }

    @Test
    void init_ShouldSetDefaultTimezoneToLisbon() {
        app.init();
        TimeZone tz = TimeZone.getDefault();
        assertEquals("Europe/Lisbon", tz.getID(), "O timezone global deve ser Europe/Lisbon");
    }
}
