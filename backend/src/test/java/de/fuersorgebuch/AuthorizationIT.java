package de.fuersorgebuch;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.fuersorgebuch.support.Api;
import de.fuersorgebuch.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Für jeden Endpunkt: falsche Rolle → 403, kein Mitglied → 404, nicht angemeldet → 401. */
class AuthorizationIT extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    Api verwalter;
    Api mitwirkend;
    Api lesend;
    Api fremd;
    String book;

    @BeforeEach
    void setUp() throws Exception {
        verwalter = Api.userWithSecondFactor(mvc, "Verwalter");
        mitwirkend = Api.registered(mvc, "Mitwirkend");
        lesend = Api.registered(mvc, "Lesend");
        fremd = Api.userWithSecondFactor(mvc, "Fremd");
        book = verwalter.json(verwalter.post("/api/v1/books",
                Map.of("wardName", "Testperson B", "representationType", "VOLLMACHT"))).get("id").asText();
        verwalter.post(members(), Map.of("email", mitwirkend.email, "role", "MITWIRKEND", "canSeeHealth", false))
                .andExpect(status().isCreated());
        verwalter.post(members(), Map.of("email", lesend.email, "role", "LESEND", "canSeeHealth", false))
                .andExpect(status().isCreated());
    }

    @Test
    void createBookRequiresSecondFactor() throws Exception {
        mitwirkend.post("/api/v1/books", Map.of("wardName", "X", "representationType", "BEFREIT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SECOND_FACTOR_REQUIRED"));
    }

    @Test
    void addMemberOnlyVerwalter() throws Exception {
        for (Api a : new Api[] {mitwirkend, lesend}) {
            a.post(members(), Map.of("email", fremd.email, "role", "LESEND", "canSeeHealth", false))
                    .andExpect(status().isForbidden());
        }
        fremd.post(members(), Map.of("email", fremd.email, "role", "LESEND", "canSeeHealth", false))
                .andExpect(status().isNotFound());
    }

    @Test
    void changeMemberOnlyVerwalter() throws Exception {
        for (Api a : new Api[] {mitwirkend, lesend}) {
            a.patch(members() + "/" + lesend.id, Map.of("canSeeHealth", true)).andExpect(status().isForbidden());
        }
        fremd.patch(members() + "/" + lesend.id, Map.of("canSeeHealth", true)).andExpect(status().isNotFound());
    }

    @Test
    void removeMemberOnlyVerwalter() throws Exception {
        for (Api a : new Api[] {mitwirkend, lesend}) {
            a.delete(members() + "/" + lesend.id).andExpect(status().isForbidden());
        }
        fremd.delete(members() + "/" + lesend.id).andExpect(status().isNotFound());
        verwalter.delete(members() + "/" + lesend.id).andExpect(status().isNoContent());
    }

    @Test
    void verwalterCannotBeDemotedOrDuplicated() throws Exception {
        verwalter.patch(members() + "/" + verwalter.id, Map.of("role", "LESEND")).andExpect(status().isBadRequest());
        verwalter.delete(members() + "/" + verwalter.id).andExpect(status().isBadRequest());
        verwalter.patch(members() + "/" + lesend.id, Map.of("role", "VERWALTER")).andExpect(status().isBadRequest());
    }

    @Test
    void readEndpointsHideBookFromNonMembers() throws Exception {
        for (String url : new String[] {"/api/v1/books/" + book, members(), "/api/v1/books/" + book + "/audit",
                "/api/v1/books/" + book + "/audit/verify"}) {
            fremd.get(url).andExpect(status().isNotFound());
            lesend.get(url).andExpect(status().isOk());
        }
        fremd.get("/api/v1/books").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void emailsOfMembersVisibleOnlyToVerwalter() throws Exception {
        lesend.get(members()).andExpect(jsonPath("$[0].email").doesNotExist());
        verwalter.get(members()).andExpect(jsonPath("$[0].email").exists());
    }

    @Test
    void unauthenticatedGets401() throws Exception {
        Api anon = Api.registered(mvc, "Anon");
        anon.newSession();
        anon.get("/api/v1/me").andExpect(status().isUnauthorized());
        anon.get("/api/v1/books").andExpect(status().isUnauthorized());
        anon.post("/api/v1/books", Map.of("wardName", "X", "representationType", "BEFREIT"))
                .andExpect(status().isUnauthorized());
        anon.get("/api/v1/books/" + book + "/audit").andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordAndUnknownEmailLookIdentical() throws Exception {
        Api a = Api.registered(mvc, "Login");
        a.newSession();
        a.post("/api/v1/auth/login", Map.of("email", a.email, "password", "falsch-falsch-falsch"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        a.post("/api/v1/auth/login", Map.of("email", "niemand@example.test", "password", "falsch-falsch-falsch"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    private String members() {
        return "/api/v1/books/" + book + "/members";
    }
}
