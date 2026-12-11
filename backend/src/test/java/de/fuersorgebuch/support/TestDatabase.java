package de.fuersorgebuch.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Stellt eine frische PostgreSQL-Datenbank mit beiden Rollen bereit.
 * Ist FSB_TEST_ADMIN_URL gesetzt (z. B. lokale Instanz oder CI-Service), wird diese genutzt,
 * sonst startet Testcontainers einen Container.
 */
public final class TestDatabase {

    public static final String OWNER = "fsb_owner_test";
    public static final String APP = "fsb_app_test";
    public static final String PASSWORD = "test-only-password";

    private static TestDatabase instance;

    public final String jdbcUrl;
    public final String adminUser;
    public final String adminPassword;

    private TestDatabase(String jdbcUrl, String adminUser, String adminPassword) {
        this.jdbcUrl = jdbcUrl;
        this.adminUser = adminUser;
        this.adminPassword = adminPassword;
    }

    public static synchronized TestDatabase get() {
        if (instance == null) {
            instance = create();
        }
        return instance;
    }

    @SuppressWarnings("resource")
    private static TestDatabase create() {
        String adminUrl = System.getenv("FSB_TEST_ADMIN_URL");
        String adminUser = System.getenv().getOrDefault("FSB_TEST_ADMIN_USER", "postgres");
        String adminPassword = System.getenv().getOrDefault("FSB_TEST_ADMIN_PASSWORD", "postgres");
        if (adminUrl == null) {
            var container = new PostgreSQLContainer<>("postgres:16-alpine");
            container.start();
            adminUrl = container.getJdbcUrl();
            adminUser = container.getUsername();
            adminPassword = container.getPassword();
        }
        String dbName = "fsb_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try (Connection c = DriverManager.getConnection(adminUrl, adminUser, adminPassword);
                Statement s = c.createStatement()) {
            s.execute("do $$ begin "
                    + "if not exists (select 1 from pg_roles where rolname = '" + OWNER + "') then "
                    + "create role " + OWNER + " login password '" + PASSWORD + "'; end if; "
                    + "if not exists (select 1 from pg_roles where rolname = '" + APP + "') then "
                    + "create role " + APP + " login password '" + PASSWORD + "' nobypassrls; end if; "
                    + "end $$");
            s.execute("create database " + dbName + " owner " + OWNER);
        } catch (SQLException e) {
            throw new IllegalStateException("Testdatenbank nicht anlegbar", e);
        }
        String url = adminUrl.replaceFirst("/[^/?]+(\\?|$)", "/" + dbName + "$1");
        try (Connection c = DriverManager.getConnection(url, adminUser, adminPassword);
                Statement s = c.createStatement()) {
            s.execute("revoke all on schema public from public");
            s.execute("grant usage on schema public to " + APP);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return new TestDatabase(url, adminUser, adminPassword);
    }

    public Connection admin() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, adminUser, adminPassword);
    }

    public Connection app() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, APP, PASSWORD);
    }
}
