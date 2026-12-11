package de.fuersorgebuch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.fuersorgebuch.support.Api;
import de.fuersorgebuch.support.IntegrationTest;
import de.fuersorgebuch.support.TestDatabase;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Prüft die Schutzschicht in der Datenbank unabhängig vom Java-Code. */
class DatabaseSecurityIT extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void rowLevelSecurityHidesBooksOfOtherUsers() throws Exception {
        Api owner = Api.userWithSecondFactor(mvc, "Eigner");
        String book = owner.json(owner.post("/api/v1/books",
                Map.of("wardName", "Testperson C", "representationType", "BEFREIT"))).get("id").asText();

        try (Connection c = TestDatabase.get().app()) {
            c.setAutoCommit(false);
            assertThat(countAs(c, owner.id, "select count(*) from book where id = '" + book + "'")).isEqualTo(1);
            assertThat(countAs(c, UUID.randomUUID(), "select count(*) from book where id = '" + book + "'")).isZero();
            assertThat(countAs(c, UUID.randomUUID(), "select count(*) from membership where book_id = '" + book + "'")).isZero();
            assertThat(countAs(c, UUID.randomUUID(), "select count(*) from audit_event where book_id = '" + book + "'")).isZero();
            // ohne gesetzten Nutzer sieht die Anwendung nichts
            assertThat(countAs(c, null, "select count(*) from book")).isZero();
            c.rollback();
        }
    }

    @Test
    void nonMemberCannotInsertMembershipEvenWithDirectSql() throws Exception {
        Api owner = Api.userWithSecondFactor(mvc, "Eigner");
        Api intruder = Api.registered(mvc, "Fremd");
        String book = owner.json(owner.post("/api/v1/books",
                Map.of("wardName", "Testperson D", "representationType", "BEFREIT"))).get("id").asText();
        try (Connection c = TestDatabase.get().app()) {
            c.setAutoCommit(false);
            setUser(c, intruder.id);
            assertThatThrownBy(() -> {
                try (Statement s = c.createStatement()) {
                    s.execute("insert into membership (book_id, user_id, role) values ('" + book + "', '"
                            + intruder.id + "', 'VERWALTER')");
                }
            }).isInstanceOf(SQLException.class).hasMessageContaining("row-level security");
            c.rollback();
        }
    }

    @Test
    void applicationRoleCannotUpdateOrDeleteAuditEvents() throws Exception {
        Api u = Api.registered(mvc, "Audit");
        try (Connection c = TestDatabase.get().app()) {
            c.setAutoCommit(false);
            setUser(c, u.id);
            assertThatThrownBy(() -> exec(c, "update audit_event set action = 'X'"))
                    .hasMessageContaining("permission denied");
            c.rollback();
            setUser(c, u.id);
            assertThatThrownBy(() -> exec(c, "delete from audit_event"))
                    .hasMessageContaining("permission denied");
            c.rollback();
        }
    }

    @Test
    void ownerIsBlockedByTriggerToo() throws Exception {
        try (Connection c = TestDatabase.get().admin()) {
            assertThatThrownBy(() -> exec(c, "delete from audit_event"))
                    .hasMessageContaining("unveränderlich");
        }
    }

    private static void setUser(Connection c, UUID id) throws SQLException {
        try (var ps = c.prepareStatement("select set_config('app.user_id', ?, true)")) {
            ps.setString(1, id == null ? "" : id.toString());
            ps.execute();
        }
    }

    private static long countAs(Connection c, UUID user, String sql) throws SQLException {
        setUser(c, user);
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static void exec(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }
}
