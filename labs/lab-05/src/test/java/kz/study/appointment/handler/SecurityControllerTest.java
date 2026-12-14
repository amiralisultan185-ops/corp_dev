package kz.study.appointment.handler;

import kz.study.appointment.config.Application;
import kz.study.appointment.config.SecurityConfig;
import kz.study.appointment.config.SecurityErrorHandlers;
import kz.study.appointment.domain.Appointment;
import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.domain.AppointmentStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.servlet.WebMvcEndpointManagementContextConfiguration;
import org.springframework.boot.actuate.autoconfigure.health.HealthContributorAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.health.HealthEndpointAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({AppointmentController.class, AuthController.class})
@ContextConfiguration(classes = Application.class)
@Import({SecurityConfig.class, SecurityErrorHandlers.class, kz.study.appointment.config.CorrelationIdFilter.class,
        SecurityControllerTest.ServletConfig.class})
@ImportAutoConfiguration({EndpointAutoConfiguration.class, WebEndpointAutoConfiguration.class,
        WebMvcEndpointManagementContextConfiguration.class, HealthContributorAutoConfiguration.class,
        HealthEndpointAutoConfiguration.class})
class SecurityControllerTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class ServletConfig {
        // WebMvcTest supplies a test dispatcher, but Actuator requires this bean to register its mappings.
        @Bean
        DispatcherServlet dispatcherServlet() { return new DispatcherServlet(); }
    }

    private static final AppointmentId ID = AppointmentId.newId();
    private static final String PATH = "/api/v1/appointments/" + ID.value();

    @Autowired private MockMvc mvc;
    @MockitoBean private AppointmentService service;
    @MockitoBean private JwtDecoder decoder;
    @MockitoBean private AuthenticationManager authenticationManager;
    @MockitoBean private TokenService tokens;

    @Test
    void realActuatorHealthIsPublicInTheSlice() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/appointments/00000000-0000-0000-0000-000000000000", "/api/me"})
    void anonymousReadIs401BeforeTheService(String path) throws Exception {
        mvc.perform(get(path).header("X-Correlation-Id", "anonymous-read"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Correlation-Id", "anonymous-read"))
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("valid token required"))
                .andExpect(jsonPath("$.correlationId").value("anonymous-read"));
        verifyNoInteractions(service);
    }

    @Test
    void anonymousCreateAndConfirmNeverReachService() throws Exception {
        mvc.perform(post("/api/v1/appointments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessKey\":\"APT-1\",\"title\":\"Visit\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(PATH + "/confirm")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void juniorCannotConfirmEvenWhenJsonClaimsSenior() throws Exception {
        mvc.perform(post(PATH + "/confirm")
                        .with(jwt().jwt(token -> token.subject("client"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .header("X-Correlation-Id", "junior-confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actor\":\"employee\",\"role\":\"STAFF\"}"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("X-Correlation-Id", "junior-confirm"))
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("not allowed for your role"))
                .andExpect(jsonPath("$.correlationId").value("junior-confirm"));
        verifyNoInteractions(service);
    }

    @Test
    void seniorConfirmsAndActorComesOnlyFromAuthentication() throws Exception {
        when(service.confirm(ID, "actual-employee")).thenReturn(new Appointment(
                ID, "APT-1", new AppointmentStatus.Confirmed(), "Visit"));
        mvc.perform(post(PATH + "/confirm")
                        .with(jwt().jwt(token -> token.subject("actual-employee"))
                                .authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"actor\":\"forged-actor\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        verify(service).confirm(ID, "actual-employee");
    }

    @Test
    void meUsesSubjectAndAuthoritiesOfTheRequest() throws Exception {
        mvc.perform(get("/api/me").with(jwt().jwt(token -> token.subject("client"))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("client"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_CLIENT"));
    }

    @Test
    void rejectedBearerTokenHasOurErrorAndGeneratedCorrelationId() throws Exception {
        when(decoder.decode("bad-token")).thenThrow(new BadJwtException("invalid signature"));
        mvc.perform(get(PATH).header("Authorization", "Bearer bad-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("valid token required"))
                .andExpect(jsonPath("$.correlationId", matchesPattern("[0-9a-f-]{36}")));
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/anything"})
    void unmatchedPathsAre401Or403(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/heapdump", "/actuator/metrics", "/actuator/beans", "/actuator/shutdown"})
    void unexposedActuatorEndpointsAre404(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(get(path).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void blankLoginIs400BeforeAuthentication() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"secret\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION"))
                .andExpect(jsonPath("$.message").value("username must not be blank"));
        verifyNoInteractions(authenticationManager, tokens);
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown-user", "client"})
    void badUsernameAndPasswordHaveTheSame401(String username) throws Exception {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("hidden details"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Correlation-Id", "bad-login")
                        .content("{\"username\":\"" + username + "\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().stringValues("X-Correlation-Id", "bad-login"))
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("bad username or password"))
                .andExpect(jsonPath("$.correlationId").value("bad-login"));
        verifyNoInteractions(tokens);
    }
}
