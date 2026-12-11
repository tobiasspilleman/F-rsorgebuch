package de.fuersorgebuch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import de.fuersorgebuch.support.Api;
import de.fuersorgebuch.support.IntegrationTest;
import de.fuersorgebuch.support.TestDatabase;
import de.fuersorgebuch.support.TestTotp;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Abnahmekriterium M1: Zwei Nutzer, ein Buch, jede Aktion steht prüfbar im Protokoll.
 */
class M1AcceptanceIT extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void twoUsersOneBookEveryActionVerifiablyInAuditLog() throws Exception {
        Api verwalter = Api.userWithSecondFactor(mvc, "Verwalter");
        Api schwester = Api.registered(mvc, "Schwester");

        // Anmeldung mit TOTP: ohne Code abgelehnt, mit Code erfolgreich
        verwalter.newSession();
        verwalter.post("/api/v1/auth/login", Map.of("email", verwalter.email, "password", verwalter.password))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOTP_REQUIRED"));
        verwalter.post("/api/v1/auth/login", Map.of("email", verwalter.email, "password", verwalter.password,
                "totpCode", TestTotp.code(verwalter.totpSecret, 1)))
                .andExpect(status().isNoContent());
        verwalter.get("/api/v1/me").andExpect(jsonPath("$.secondFactor").value(true));

        // Buch anlegen
        String bookId = verwalter.json(verwalter.post("/api/v1/books", Map.of(
                "wardName", "Testperson A", "courtFileNo", "XVII 0/00", "representationType", "NICHT_BEFREIT"))
                .andExpect(status().isCreated())).get("id").asText();

        // Zweite Person hinzufügen, Rolle ändern
        verwalter.post("/api/v1/books/" + bookId + "/members",
                Map.of("email", schwester.email, "role", "LESEND", "canSeeHealth", false))
                .andExpect(status().isCreated());
        verwalter.patch("/api/v1/books/" + bookId + "/members/" + schwester.id, Map.of("role", "MITWIRKEND"))
                .andExpect(status().isNoContent());

        // Beide sehen das Buch
        schwester.get("/api/v1/books").andExpect(jsonPath("$[0].id").value(bookId))
                .andExpect(jsonPath("$[0].myRole").value("MITWIRKEND"));
        verwalter.get("/api/v1/books/" + bookId + "/members").andExpect(jsonPath("$.length()").value(2));

        // Protokoll: jede Aktion steht drin, für beide lesbar
        JsonNode audit = schwester.json(schwester.get("/api/v1/books/" + bookId + "/audit").andExpect(status().isOk()));
        List<String> actions = new ArrayList<>();
        audit.forEach(e -> actions.add(e.get("action").asText()));
        assertThat(actions).containsExactly("BOOK_CREATED", "MEMBER_ADDED", "MEMBER_ADDED", "MEMBER_CHANGED");
        audit.forEach(e -> assertThat(e.get("actorId").asText()).isEqualTo(verwalter.id.toString()));
        assertThat(audit.get(0).get("prevHash").asText()).isEqualTo("0".repeat(64));
        for (int i = 1; i < audit.size(); i++) {
            assertThat(audit.get(i).get("prevHash").asText()).isEqualTo(audit.get(i - 1).get("hash").asText());
        }
        // Keine Namen im Protokoll
        assertThat(audit.toString()).doesNotContain("Testperson A").doesNotContain(schwester.email);

        // Prüfbar: Kette intakt
        schwester.get("/api/v1/books/" + bookId + "/audit/verify")
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.checked").value(4));

        // Manipulation (nur mit Superuser-Rechten möglich) wird erkannt
        long secondSeq = audit.get(1).get("seq").asLong();
        try (Connection c = TestDatabase.get().admin(); Statement s = c.createStatement()) {
            s.execute("alter table audit_event disable trigger audit_event_no_update");
            s.execute("update audit_event set payload_json = '{\"role\":\"LESEND\"}' where seq = " + secondSeq);
            s.execute("alter table audit_event enable trigger audit_event_no_update");
        }
        verwalter.get("/api/v1/books/" + bookId + "/audit/verify")
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.firstBrokenSeq").value(secondSeq));
    }
}
