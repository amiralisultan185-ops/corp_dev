package kz.study.appointment.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.study.appointment.config.Application;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "test"})
class ProductionSecurityIntegrationTest {
    private static final String PASSWORD = "server-integration-test-password";
    private static final String HASH = PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(PASSWORD);
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;

    @DynamicPropertySource
    static void productionSettings(DynamicPropertyRegistry settings) {
        settings.add("spring.datasource.url", () -> System.getenv().getOrDefault("CSS_DEV_DB_URL", "jdbc:postgresql://localhost:55432/css"));
        settings.add("spring.datasource.username", () -> "css");
        settings.add("spring.datasource.password", () -> "css");
        settings.add("app.jwt.secret", () -> "production-integration-only-key-at-least-32-bytes");
        for (String role : new String[]{"client", "staff", "admin"}) {
            settings.add("app.production-auth." + role + ".username", () -> "defense-" + role);
            settings.add("app.production-auth." + role + ".password-hash", () -> HASH);
        }
    }

    @BeforeEach
    void clearOnlyTestAppointments() {
        assertEquals("appointment_lab5_test", jdbc.queryForObject("SELECT current_schema()", String.class));
        jdbc.execute("DELETE FROM appointment_lab5_test.appointment");
        jdbc.execute("DELETE FROM appointment_lab5_test.registered_account");
    }

    @Test
    void productionLoginAndTheThreeRoleBoundariesWorkWithRealJwt() throws Exception {
        String client = login("client"), staff = login("staff"), admin = login("admin");
        mvc.perform(get("/api/me").header("Authorization", client)).andExpect(status().isOk())
                .andExpect(jsonPath("$.authorities", contains("ROLE_CLIENT")));
        JsonNode created = mapper.readTree(mvc.perform(post("/api/v1/appointments").header("Authorization", client)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"businessKey\":\"PROD-DEMO\",\"title\":\"Consultation\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String path = "/api/v1/appointments/" + created.get("id").asText();
        for (String token : new String[]{client, admin}) {
            mvc.perform(post(path + "/confirm").header("Authorization", token)).andExpect(status().isForbidden());
        }
        assertEquals("REQUESTED", jdbc.queryForObject("SELECT status FROM appointment", String.class));
        mvc.perform(post(path + "/confirm").header("Authorization", staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", client)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", staff)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", admin)).andExpect(status().isOk());
    }

    @Test
    void productionOffersRegistrationButKeepsClassroomAccountsDisabled() throws Exception {
        mvc.perform(get("/actuator/info")).andExpect(status().isOk())
                .andExpect(jsonPath("$.app.environment").value("prod"))
                .andExpect(jsonPath("$.app['registration-enabled']").value(true))
                .andExpect(jsonPath("$.app['classroom-accounts']").value(false));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"client\",\"password\":\"client-dev\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("bad username or password"));
    }

    @Test
    void publicRegistrationPersistsBcryptAndCreatesOnlyClientWhoCanBookTheirOwnConsultation() throws Exception {
        String username = "public.client", password = "chosen-public-password";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"public.client\",\"password\":\"chosen-public-password\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.authorities", contains("ROLE_CLIENT")))
                .andExpect(jsonPath("$.password").doesNotExist());
        String hash = jdbc.queryForObject("SELECT password_hash FROM registered_account WHERE username=?", String.class, username);
        assertNotEquals(password, hash);
        assertTrue(hash.startsWith("{bcrypt}"));
        assertTrue(encoder.matches(password, hash));
        String token = login(username, password);
        login(username, password);
        mvc.perform(get("/api/me").header("Authorization", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.authorities", contains("ROLE_CLIENT")));
        JsonNode catalog = mapper.readTree(mvc.perform(get("/api/v1/catalog"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String body = "{\"businessKey\":\"PUBLIC-BOOKING\",\"title\":\"Consultation\",\"serviceId\":\"" + catalog.get(0).get("id").asText() + "\"}";
        JsonNode created = mapper.readTree(mvc.perform(post("/api/v1/appointments").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String path = "/api/v1/appointments/" + created.get("id").asText();
        mvc.perform(get(path).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get(path).header("Authorization", login("client"))).andExpect(status().isNotFound());
        mvc.perform(post(path + "/confirm").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", token)).andExpect(status().isForbidden());
        assertEquals("REQUESTED", jdbc.queryForObject("SELECT status FROM appointment", String.class));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"public.client\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void registrationCannotReplaceProvisionedAccountsOrAnExistingClientsPassword() throws Exception {
        for (String role : new String[]{"client", "staff", "admin"}) {
            mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"defense-" + role + "\",\"password\":\"replacement-password\"}"))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE"));
        }
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM registered_account", Integer.class));
        String original = "{\"username\":\"existing.public-client\",\"password\":\"original-password\"}";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(original))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"existing.public-client\",\"password\":\"replacement-password\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM registered_account", Integer.class));
        login("existing.public-client", "original-password");
    }

    @Test
    void productionRegistrationRejectsInvalidUsernameAndPasswordWithoutSavingAccount() throws Exception {
        for (String[] credentials : new String[][]{{"invalid username", "long-password"},
                {"valid.username", "short"}, {"valid.username", "Ж".repeat(40)}}) {
            mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(new RegisterRequest(credentials[0], credentials[1]))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION"));
        }
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM registered_account", Integer.class));
    }

    @Test
    void everyForbiddenActuatorEndpointReturns404ForAnonymousAndAuthenticatedUsers() throws Exception {
        String token = login("client");
        for (String endpoint : new String[]{"env", "beans", "heapdump", "shutdown", "metrics"}) {
            mvc.perform(get("/actuator/" + endpoint)).andExpect(status().isNotFound());
            mvc.perform(get("/actuator/" + endpoint).header("Authorization", token)).andExpect(status().isNotFound());
        }
    }

    private String login(String role) throws Exception {
        return login("defense-" + role, PASSWORD);
    }

    private String login(String username, String password) throws Exception {
        var response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(response).get("accessToken").asText();
    }
}
