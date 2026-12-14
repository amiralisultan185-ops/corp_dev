package kz.study.appointment.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.study.appointment.config.Application;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class LegalMarketplaceIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired LegalCatalogService catalog;

    @BeforeEach
    void prepareOnlyTestSchema() {
        assertEquals("appointment_lab5_test", jdbc.queryForObject("SELECT current_schema()", String.class));
        jdbc.execute("DELETE FROM appointment_lab5_test.appointment");
        jdbc.execute("UPDATE appointment_lab5_test.legal_service SET published=true");
    }

    @AfterEach
    void restorePublication() {
        jdbc.execute("UPDATE appointment_lab5_test.legal_service SET published=true");
    }

    @Test
    void publicCatalogAndAllFrontendAssetsLoadWithoutToken() throws Exception {
        mvc.perform(get("/api/v1/catalog"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].id").value("business-consultation"))
                .andExpect(jsonPath("$[0].company.name").value("Adilet Bureau"))
                .andExpect(jsonPath("$[0].priceFrom").value(12000))
                .andExpect(jsonPath("$[*].published", everyItem(is(true))))
                .andExpect(jsonPath("$[0].includes.length()").value(3));
        for (String path : new String[]{"/", "/auth.js", "/auth.css", "/marketplace.css"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
        mvc.perform(get("/admin")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void adminLoginGrantsOnlyAdminAndOverviewUsesPersistedCounts() throws Exception {
        String token = login("admin");
        mvc.perform(get("/api/me").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.authorities", contains("ROLE_ADMIN")));
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.services").value(6))
                .andExpect(jsonPath("$.publishedServices").value(6))
                .andExpect(jsonPath("$.appointments").value(0));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"custom-password\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"client", "employee"})
    void nonAdminsCannotReadAdminDataOrChangePublication(String username) throws Exception {
        String token = login(username);
        for (String path : new String[]{"/api/v1/admin/overview", "/api/v1/admin/catalog"}) {
            mvc.perform(get(path).header("Authorization", token)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        mvc.perform(post("/api/v1/admin/catalog/business-consultation/publication")
                        .header("Authorization", token).header("X-Correlation-Id", "catalog-permission")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"published\":false,\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("not allowed for your role"))
                .andExpect(jsonPath("$.correlationId").value("catalog-permission"));
        assertEquals(Boolean.TRUE, jdbc.queryForObject("SELECT published FROM legal_service WHERE id='business-consultation'", Boolean.class));
    }

    @Test
    void anonymousCannotReadAdminDataOrChangePublication() throws Exception {
        mvc.perform(get("/api/v1/admin/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/catalog")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/admin/catalog/business-consultation/publication")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"published\":false}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void catalogBookingUsesServerTitleAndHidingBlocksNewBookingsButPreservesExistingOnes() throws Exception {
        String client = login("client"), admin = login("admin");
        JsonNode booking = book(client, "LEGAL-EXISTING", "business-consultation");
        String path = "/api/v1/appointments/" + booking.get("id").asText();
        assertEquals("Консультация для бизнеса · Adilet Bureau", booking.get("title").asText());
        assertEquals("business-consultation", jdbc.queryForObject("SELECT legal_service_id FROM appointment", String.class));
        mvc.perform(post("/api/v1/admin/catalog/business-consultation/publication").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"published\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.published").value(false));
        assertFalse(jdbc.queryForObject("SELECT published FROM legal_service WHERE id='business-consultation'", Boolean.class));
        mvc.perform(get("/api/v1/catalog")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[*].id", not(hasItem("business-consultation"))));
        mvc.perform(post("/api/v1/appointments").header("Authorization", client).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody("LEGAL-HIDDEN", "business-consultation")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM appointment", Integer.class));
        mvc.perform(get(path).header("Authorization", client)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Консультация для бизнеса · Adilet Bureau"));
        mvc.perform(get("/api/v1/appointments").header("Authorization", client))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].serviceId").value("business-consultation"))
                .andExpect(jsonPath("$[0].companyName").value("Adilet Bureau"));
        mvc.perform(get("/api/v1/admin/catalog").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6)).andExpect(jsonPath("$[0].published").value(false));
        mvc.perform(post("/api/v1/admin/catalog/business-consultation/publication").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"published\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.published").value(true));
        mvc.perform(get("/api/v1/catalog")).andExpect(jsonPath("$.length()").value(6));
    }

    @Test
    void adminCanReadAllBookingsButOnlyStaffCanDecideAndOnlyClientCanCreate() throws Exception {
        String client = login("client"), admin = login("admin"), employee = login("employee");
        JsonNode booking = book(client, "LEGAL-ROLE-MATRIX", "contract-review");
        String path = "/api/v1/appointments/" + booking.get("id").asText();
        mvc.perform(get(path).header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/appointments").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        for (String token : new String[]{client, admin}) {
            mvc.perform(post(path + "/confirm").header("Authorization", token)).andExpect(status().isForbidden());
        }
        for (String token : new String[]{admin, employee}) {
            mvc.perform(post("/api/v1/appointments").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                            .content(bookingBody("LEGAL-DENIED", "contract-review"))).andExpect(status().isForbidden());
        }
        assertEquals("REQUESTED", jdbc.queryForObject("SELECT status FROM appointment", String.class));
        mvc.perform(post(path + "/confirm").header("Authorization", employee))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", admin))
                .andExpect(jsonPath("$.appointments").value(1)).andExpect(jsonPath("$.confirmed").value(1))
                .andExpect(jsonPath("$.requested").value(0));
    }

    @Test
    void publicationRequiresBooleanAndKnownServiceAndMissingServiceCreatesNoRows() throws Exception {
        String admin = login("admin"), client = login("client");
        mvc.perform(post("/api/v1/admin/catalog/business-consultation/publication").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION"));
        mvc.perform(post("/api/v1/admin/catalog/missing/publication").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"published\":false}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/api/v1/appointments").header("Authorization", client).contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody("LEGAL-MISSING", "missing"))).andExpect(status().isNotFound());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM appointment", Integer.class));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void serviceBoundaryAlsoRejectsNonAdminPublication() {
        assertThrows(AccessDeniedException.class, () -> catalog.publish("business-consultation", false));
        assertEquals(Boolean.TRUE, jdbc.queryForObject("SELECT published FROM legal_service WHERE id='business-consultation'", Boolean.class));
    }

    private String login(String username) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + username + "-dev\"}";
        return "Bearer " + mapper.readTree(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asText();
    }

    private JsonNode book(String client, String key, String serviceId) throws Exception {
        return mapper.readTree(mvc.perform(post("/api/v1/appointments").header("Authorization", client)
                        .contentType(MediaType.APPLICATION_JSON).content(bookingBody(key, serviceId)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private String bookingBody(String key, String serviceId) {
        return "{\"businessKey\":\"" + key + "\",\"title\":\"Forged title must not be used\",\"serviceId\":\"" + serviceId + "\"}";
    }
}
