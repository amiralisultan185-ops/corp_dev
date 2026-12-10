package kz.study.appointment.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import kz.study.appointment.config.*;
import kz.study.appointment.domain.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AppointmentController.class)
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, SecurityErrorHandlers.class, CorrelationIdFilter.class})
class CorrelationFilterTest {
    private static final AppointmentId ID = AppointmentId.newId();
    private static final String PATH = "/api/v1/appointments/" + ID.value();
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @MockitoBean private AppointmentService service;
    @MockitoBean private JwtDecoder decoder;

    static Stream<String> invalidHeaders() {
        return Stream.of(null, "", "   ", "apt with space", "x".repeat(65));
    }

    @ParameterizedTest
    @MethodSource("invalidHeaders")
    void generatesOneUuidBeforeSecurityAndReusesItInThe401(String input) throws Exception {
        var request = get(PATH);
        if (input != null) request.header("X-Correlation-Id", input);
        var response = mvc.perform(request).andExpect(status().isUnauthorized()).andReturn().getResponse();
        String id = response.getHeader("X-Correlation-Id");
        assertNotNull(id);
        assertDoesNotThrow(() -> UUID.fromString(id));
        assertEquals(id, mapper.readTree(response.getContentAsString()).get("correlationId").asText());
        assertNull(MDC.get("correlationId"));
    }

    @ParameterizedTest
    @MethodSource("invalidHeaders")
    void adviceUsesTheSameGeneratedIdFor400(String input) throws Exception {
        var request = post("/api/v1/appointments")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"businessKey\":\"APT-1\",\"title\":\"\"}");
        if (input != null) request.header("X-Correlation-Id", input);
        var response = mvc.perform(request).andExpect(status().isBadRequest()).andReturn().getResponse();
        String id = response.getHeader("X-Correlation-Id");
        assertDoesNotThrow(() -> UUID.fromString(id));
        assertEquals(id, mapper.readTree(response.getContentAsString()).get("correlationId").asText());
        assertNull(MDC.get("correlationId"));
    }

    @Test
    void cleanIdSurvivesSuccessAndForbiddenResponses() throws Exception {
        when(service.request(any(), anyString(), anyString(), anyString())).thenReturn(
                new Appointment(ID, "APT-1", new AppointmentStatus.Requested(), "Visit"));
        mvc.perform(post("/api/v1/appointments")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .header("X-Correlation-Id", "apt-4421").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessKey\":\"APT-1\",\"title\":\"Visit\"}"))
                .andExpect(status().isCreated()).andExpect(header().string("X-Correlation-Id", "apt-4421"));
        mvc.perform(post(PATH + "/confirm")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .header("X-Correlation-Id", "apt-4421"))
                .andExpect(status().isForbidden()).andExpect(header().string("X-Correlation-Id", "apt-4421"))
                .andExpect(jsonPath("$.correlationId").value("apt-4421"));
        assertNull(MDC.get("correlationId"));
    }
}
