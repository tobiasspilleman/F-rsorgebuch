package de.fuersorgebuch.support;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Ein Testnutzer mit eigener Sitzung gegen die echte Anwendung (MockMvc, echte Datenbank). */
public final class Api {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final MockMvc mvc;
    private MockHttpSession session = new MockHttpSession();
    private String csrfToken;
    public final String email;
    public final String password = "Test-Passwort-1234";
    public UUID id;
    public String totpSecret;

    private Api(MockMvc mvc, String email) {
        this.mvc = mvc;
        this.email = email;
    }

    /** Registriert, meldet an, aktiviert TOTP (zweiter Faktor) und meldet erneut an. */
    public static Api userWithSecondFactor(MockMvc mvc, String name) throws Exception {
        Api a = registered(mvc, name);
        a.enableTotp();
        return a;
    }

    public static Api registered(MockMvc mvc, String name) throws Exception {
        String email = name + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
        Api a = new Api(mvc, email);
        JsonNode r = a.json(a.post("/api/v1/auth/register",
                Map.of("email", email, "displayName", name, "password", a.password)).andReturn()
                .getResponse().getContentAsString());
        a.id = UUID.fromString(r.get("id").asText());
        a.post("/api/v1/auth/login", Map.of("email", email, "password", a.password));
        return a;
    }

    public void enableTotp() throws Exception {
        JsonNode setup = json(post("/api/v1/me/totp/setup", Map.of()).andReturn().getResponse().getContentAsString());
        totpSecret = setup.get("secret").asText();
        post("/api/v1/me/totp/enable", Map.of("code", TestTotp.code(totpSecret, 0)));
    }

    public void newSession() {
        session = new MockHttpSession();
        csrfToken = null;
    }

    public ResultActions get(String url) throws Exception {
        return perform(MockMvcRequestBuilders.get(url));
    }

    public ResultActions post(String url, Object body) throws Exception {
        return perform(MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
    }

    public ResultActions patch(String url, Object body) throws Exception {
        return perform(MockMvcRequestBuilders.patch(url).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
    }

    public ResultActions delete(String url) throws Exception {
        return perform(MockMvcRequestBuilders.delete(url));
    }

    public JsonNode json(ResultActions r) throws Exception {
        return json(r.andReturn().getResponse().getContentAsString());
    }

    private JsonNode json(String s) throws Exception {
        return JSON.readTree(s);
    }

    /** Echter SPA-Ablauf: Cookie XSRF-TOKEN lesen, als Header X-XSRF-TOKEN zurücksenden. */
    private ResultActions perform(MockHttpServletRequestBuilder b) throws Exception {
        if (csrfToken == null) {
            remember(mvc.perform(MockMvcRequestBuilders.get("/api/v1/auth/csrf").session(session)));
        }
        b.session(session).cookie(new Cookie("XSRF-TOKEN", csrfToken)).header("X-XSRF-TOKEN", csrfToken);
        return remember(mvc.perform(b));
    }

    private ResultActions remember(ResultActions r) {
        Cookie c = r.andReturn().getResponse().getCookie("XSRF-TOKEN");
        if (c != null && c.getValue() != null && !c.getValue().isEmpty()) {
            csrfToken = c.getValue();
        }
        return r;
    }
}
