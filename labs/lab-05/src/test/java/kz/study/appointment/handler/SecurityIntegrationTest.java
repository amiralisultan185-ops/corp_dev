package kz.study.appointment.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.study.appointment.config.Application;
import kz.study.appointment.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class SecurityIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AppointmentService service;
    @Autowired private InMemoryUserDetailsManager users;

    @BeforeEach
    void clearOnlyLab5TestRows() {
        assertEquals("appointment_lab5_test", jdbc.queryForObject("SELECT current_schema()", String.class));
        jdbc.execute("DELETE FROM appointment_lab5_test.appointment");
        jdbc.execute("DELETE FROM appointment_lab5_test.registered_account");
    }

    @Test
    void registersCustomCredentialsPersistsHashAndNeverGrantsRequestedSeniorRole() throws Exception {
        String body = "{\"username\":\"my.account\",\"password\":\"my-chosen-password\",\"role\":\"STAFF\"}";
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("my.account"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_CLIENT"))
                .andExpect(jsonPath("$.password").doesNotExist());
        String hash = jdbc.queryForObject("SELECT password_hash FROM registered_account WHERE username='my.account'", String.class);
        assertNotEquals("my-chosen-password", hash);
        assertTrue(hash.startsWith("{bcrypt}"));
        String token = login("my.account", "my-chosen-password");
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("my.account"));
        mvc.perform(post("/api/v1/appointments/00000000-0000-0000-0000-000000000000/confirm")
                        .header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        failedLogin("my.account", "different-password");
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE"));
    }

    @Test
    void registrationRejectsReservedNamesAndInvalidFields() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"employee\",\"password\":\"custom-password\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"my.account\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION"));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM registered_account", Integer.class));
    }

    @Test
    void realLoginJuniorDenialSeniorChangeAndLogoutPath() throws Exception {
        String junior = login("client", "client-dev");
        JsonNode created = mapper.readTree(mvc.perform(post("/api/v1/appointments")
                        .header("Authorization", "Bearer " + junior).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessKey\":\"APT-AUTH\",\"title\":\"First visit\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String path = "/api/v1/appointments/" + created.get("id").asText();

        mvc.perform(post(path + "/confirm").header("Authorization", "Bearer " + junior))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertEquals("REQUESTED", storedStatus());
        String senior = login("employee", "employee-dev");
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + senior))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("employee"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_STAFF"));
        mvc.perform(post(path + "/confirm").header("Authorization", "Bearer " + senior))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertEquals("CONFIRMED", storedStatus());
        mvc.perform(post(path + "/confirm").header("Authorization", "Bearer " + senior))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
        assertEquals("CONFIRMED", storedStatus());
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM appointment", Integer.class));
    }

    @Test
    void clientsSeeOnlyTheirRequestsAndEmployeeAcceptsThem() throws Exception {
        for (String name : new String[]{"client.one", "client.two"}) {
            mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"" + name + "\",\"password\":\"own-password-123\"}"))
                    .andExpect(status().isCreated());
        }
        String first = login("client.one", "own-password-123");
        String second = login("client.two", "own-password-123");
        String employee = login("employee", "employee-dev");
        JsonNode created = mapper.readTree(mvc.perform(post("/api/v1/appointments")
                        .header("Authorization", "Bearer " + first).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessKey\":\"APT-CLIENT-REQUEST\",\"title\":\"My visit\",\"client\":\"client.two\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String path = "/api/v1/appointments/" + created.get("id").asText();
        mvc.perform(get("/api/v1/appointments").header("Authorization", "Bearer " + first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].client").value("client.one"));
        mvc.perform(get("/api/v1/appointments").header("Authorization", "Bearer " + second))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(path).header("Authorization", "Bearer " + second))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/appointments").header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].client").value("client.one"));
        mvc.perform(post("/api/v1/appointments").header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"businessKey\":\"OTHER\",\"title\":\"Visit\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(path + "/confirm").header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(get(path).header("Authorization", "Bearer " + first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void staffRejectsWithReasonAndOnlyOwnerCanDeleteRejectedRequest() throws Exception {
        String client = login("client", "client-dev");
        String employee = login("employee", "employee-dev");
        String path = createRequest(client, "APT-REJECT");
        mvc.perform(post(path + "/reject").header("Authorization", "Bearer " + client)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"No availability\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(path + "/reject").header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest());
        assertEquals("REQUESTED", storedStatus());
        mvc.perform(post(path + "/reject").header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"No availability\",\"actor\":\"forged\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("No availability"));
        assertEquals("employee", jdbc.queryForObject("SELECT rejected_by FROM appointment", String.class));
        mvc.perform(get(path).header("Authorization", "Bearer " + client))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rejectionReason").value("No availability"));
        mvc.perform(get("/api/v1/appointments").header("Authorization", "Bearer " + client))
                .andExpect(jsonPath("$[0].rejectionReason").value("No availability"));
        mvc.perform(post(path + "/confirm").header("Authorization", "Bearer " + employee))
                .andExpect(status().isConflict());
        mvc.perform(delete(path).header("Authorization", "Bearer " + employee)).andExpect(status().isForbidden());
        mvc.perform(delete(path)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"other.client\",\"password\":\"other-password\"}"))
                .andExpect(status().isCreated());
        String other = login("other.client", "other-password");
        mvc.perform(delete(path).header("Authorization", "Bearer " + other)).andExpect(status().isNotFound());
        mvc.perform(delete(path).header("Authorization", "Bearer " + client)).andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", "Bearer " + client)).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization", "Bearer " + employee)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/appointments").header("Authorization", "Bearer " + employee))
                .andExpect(jsonPath("$.length()").value(0));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM appointment WHERE deleted_at IS NOT NULL AND status='REJECTED'", Integer.class));
    }

    @Test
    void requestedCanBeDeletedButConfirmedCannot() throws Exception {
        String client = login("client", "client-dev");
        String employee = login("employee", "employee-dev");
        String deleted = createRequest(client, "APT-DELETE-PENDING");
        mvc.perform(delete(deleted).header("Authorization", "Bearer " + client)).andExpect(status().isNoContent());
        mvc.perform(post(deleted + "/confirm").header("Authorization", "Bearer " + employee)).andExpect(status().isNotFound());
        String confirmed = createRequest(client, "APT-KEEP-CONFIRMED");
        mvc.perform(post(confirmed + "/confirm").header("Authorization", "Bearer " + employee)).andExpect(status().isOk());
        mvc.perform(delete(confirmed).header("Authorization", "Bearer " + client)).andExpect(status().isConflict());
        mvc.perform(get(confirmed).header("Authorization", "Bearer " + client))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    private String createRequest(String token, String key) throws Exception {
        var result = mvc.perform(post("/api/v1/appointments").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"businessKey\":\"" + key + "\",\"title\":\"Test visit\"}"))
                .andExpect(status().isCreated()).andReturn();
        return "/api/v1/appointments/" + mapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    @WithMockUser(username = "client", roles = "CLIENT")
    void directServiceCallAlsoRejectsJuniorBeforeDatabaseChange() {
        Appointment created = service.register(AppointmentId.newId(), "APT-METHOD", "Visit");
        assertThrows(AccessDeniedException.class, () -> service.confirm(created.id(), "forged-employee"));
        assertEquals("REQUESTED", storedStatus());
    }

    @Test
    @WithMockUser(username = "employee", roles = "STAFF")
    void directServiceCallAllowsSenior() {
        Appointment created = service.register(AppointmentId.newId(), "APT-METHOD", "Visit");
        assertEquals("CONFIRMED", service.confirm(created.id(), "employee").status().token());
        assertEquals("CONFIRMED", storedStatus());
    }

    @Test
    void realHealthDocsAndStaticAssetsArePublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/appointments/{id}/confirm'].post.responses['403']").exists());
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
        mvc.perform(get("/appointments")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/index.html")).andExpect(status().isOk());
        mvc.perform(get("/auth.css")).andExpect(status().isOk());
        mvc.perform(get("/auth.js")).andExpect(status().isOk());
    }

    @Test
    void realBcryptLoginFailuresAreIdentical() throws Exception {
        String unknown = failedLogin("nobody", "wrong");
        String wrongPassword = failedLogin("client", "wrong");
        assertEquals(mapper.readTree(unknown), mapper.readTree(wrongPassword));
        assertTrue(users.loadUserByUsername("client").getPassword().startsWith("{bcrypt}"));
        assertTrue(users.loadUserByUsername("employee").getPassword().startsWith("{bcrypt}"));
    }

    private String login(String username, String password) throws Exception {
        String response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("accessToken").asText();
    }

    private String failedLogin(String username, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", "same-failed-login")
                        .content(mapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("bad username or password"))
                .andReturn().getResponse().getContentAsString();
    }

    private String storedStatus() {
        return jdbc.queryForObject("SELECT status FROM appointment", String.class);
    }
}
