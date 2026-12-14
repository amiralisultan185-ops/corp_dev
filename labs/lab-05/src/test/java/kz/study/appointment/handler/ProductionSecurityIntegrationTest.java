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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void productionDoesNotOfferDevRegistrationOrClassroomAccounts() throws Exception {
        mvc.perform(get("/actuator/info")).andExpect(status().isOk())
                .andExpect(jsonPath("$.app.environment").value("prod"))
                .andExpect(jsonPath("$.app['registration-enabled']").value(false))
                .andExpect(jsonPath("$.app['classroom-accounts']").value(false));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-new-account\",\"password\":\"test-password-123\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"client\",\"password\":\"client-dev\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("bad username or password"));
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
        var response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"defense-" + role + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(response).get("accessToken").asText();
    }
}
