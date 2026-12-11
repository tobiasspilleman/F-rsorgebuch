package de.fuersorgebuch.support;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    /** Nur für Tests. Echte Schlüssel kommen aus der Umgebung. */
    public static final String TEST_MASTER_KEY = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        TestDatabase db = TestDatabase.get();
        r.add("spring.datasource.url", () -> db.jdbcUrl);
        r.add("spring.datasource.username", () -> TestDatabase.APP);
        r.add("spring.datasource.password", () -> TestDatabase.PASSWORD);
        r.add("spring.flyway.url", () -> db.jdbcUrl);
        r.add("spring.flyway.user", () -> TestDatabase.OWNER);
        r.add("spring.flyway.password", () -> TestDatabase.PASSWORD);
        r.add("spring.flyway.placeholders.appRole", () -> TestDatabase.APP);
        r.add("fsb.crypto.master-key", () -> TEST_MASTER_KEY);
        // Alle Tests kommen von 127.0.0.1; das Limit selbst prüft RateLimiterTest
        r.add("fsb.rate-limit.login-max-attempts", () -> "100000");
    }
}
