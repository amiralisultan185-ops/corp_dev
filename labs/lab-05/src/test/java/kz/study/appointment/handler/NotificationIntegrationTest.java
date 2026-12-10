package kz.study.appointment.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.MeterRegistry;
import kz.study.appointment.config.Application;
import kz.study.appointment.domain.AppointmentId;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = Application.class)
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@ExtendWith(OutputCaptureExtension.class)
class NotificationIntegrationTest {
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();
    private static final HttpServer SERVER = server();
    private static final AtomicInteger CALLS = new AtomicInteger();
    private static final AtomicInteger RESPONSE = new AtomicInteger();
    private static final AtomicInteger DELAY = new AtomicInteger();
    private static final AtomicReference<String> CORRELATION = new AtomicReference<>();
    private static final AtomicReference<String> COMMITTED_STATUS = new AtomicReference<>();
    private static JdbcTemplate database;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private AppointmentService service;
    @Autowired private MeterRegistry meters;
    @Autowired private PlatformTransactionManager transactions;

    private static HttpServer server() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(EXECUTOR);
            server.createContext("/notifications", exchange -> {
                CALLS.incrementAndGet();
                CORRELATION.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
                // This server thread uses a different DB connection: an uncommitted row is invisible here.
                COMMITTED_STATUS.set(database.queryForObject("SELECT status FROM appointment", String.class));
                exchange.getRequestBody().readAllBytes();
                try {
                    Thread.sleep(DELAY.get());
                    exchange.sendResponseHeaders(RESPONSE.get(), -1);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } finally {
                    exchange.close();
                }
            });
            server.start();
            return server;
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    @DynamicPropertySource
    static void downstream(DynamicPropertyRegistry properties) {
        properties.add("app.downstream.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
    }

    @BeforeEach
    void prepare() {
        assertEquals("appointment_lab5_test", jdbc.queryForObject("SELECT current_schema()", String.class));
        jdbc.execute("DELETE FROM appointment_lab5_test.appointment");
        database = jdbc;
        CALLS.set(0);
        RESPONSE.set(204);
        DELAY.set(0);
        CORRELATION.set(null);
        COMMITTED_STATUS.set(null);
    }

    @AfterAll
    static void closeSocketServer() {
        SERVER.stop(0);
        EXECUTOR.shutdownNow();
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 429, 503})
    void failedSideEffectKeepsCommittedRowAnd200AndNeverPostsTwice(int response, CapturedOutput output) throws Exception {
        RESPONSE.set(response);
        String path = request("APT-NOTIFY");
        confirm(path, "apt-4421");
        assertEquals("CONFIRMED", storedStatus());
        assertEquals("CONFIRMED", COMMITTED_STATUS.get());
        assertEquals("apt-4421", CORRELATION.get());
        confirm(path, "apt-repeat");
        assertEquals(1, CALLS.get());
        String line = output.getOut().lines().filter(text -> text.contains("notifier failed")
                && text.contains("correlationId=apt-4421")).findFirst().orElseThrow();
        assertFalse(line.contains("PRIVATE TITLE"));
        assertFalse(line.contains("Bearer"));
        assertFalse(line.contains("employee"));
        assertNotNull(meters.find("http.client.requests").timer());
    }

    @Test
    void realTimeoutKeepsConfirmedAndGeneratedIdInOutboundAndResponse() throws Exception {
        DELAY.set(3000); // Dev timeout stays 2s; 200ms belongs only to the plain socket test.
        String path = request("APT-TIMEOUT");
        var response = mvc.perform(post(path + "/confirm")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andReturn().getResponse();
        String correlation = response.getHeader("X-Correlation-Id");
        assertDoesNotThrow(() -> UUID.fromString(correlation));
        assertEquals(correlation, CORRELATION.get());
        assertEquals("CONFIRMED", storedStatus());
        assertEquals("CONFIRMED", COMMITTED_STATUS.get());
        confirm(path, "apt-repeat");
        assertEquals(1, CALLS.get());
    }

    @Test
    void successNotifiesOnceAndRollbackNeverNotifies() throws Exception {
        String path = request("APT-ROLLBACK");
        AppointmentId id = AppointmentId.parse(path.substring(path.lastIndexOf('/') + 1));
        // Set the security context through the real MVC chain for the subsequent success.
        new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
            var authentication = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                    "employee", "unused", java.util.List.of(new SimpleGrantedAuthority("ROLE_STAFF")));
            var context = org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            org.springframework.security.core.context.SecurityContextHolder.setContext(context);
            try {
                service.confirm(id, "employee");
                transaction.setRollbackOnly();
            } finally {
                org.springframework.security.core.context.SecurityContextHolder.clearContext();
            }
        });
        assertEquals("REQUESTED", storedStatus());
        assertEquals(0, CALLS.get());
        confirm(path, "apt-success");
        confirm(path, "apt-repeat");
        assertEquals(1, CALLS.get());
        assertEquals("CONFIRMED", COMMITTED_STATUS.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/heapdump", "/actuator/metrics"})
    void unexposedEndpointsStay404(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @Test
    void healthAndInfoArePublicAndConfirmDocsDescribeSideEffect() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", true));
        mvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/appointments/{id}/confirm'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/appointments/{id}/confirm'].post.responses['503']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/appointments/{id}/confirm'].post.responses['422']").doesNotExist());
    }

    private String request(String key) throws Exception {
        var response = mvc.perform(post("/api/v1/appointments")
                        .with(jwt().jwt(token -> token.subject("client"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType("application/json")
                        .content("{\"businessKey\":\"" + key + "\",\"title\":\"PRIVATE TITLE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return "/api/v1/appointments/" + mapper.readTree(response.getContentAsString()).get("id").asText();
    }

    private void confirm(String path, String correlation) throws Exception {
        mvc.perform(post(path + "/confirm").with(jwt().jwt(token -> token.subject("employee"))
                        .authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                .header("X-Correlation-Id", correlation))
                .andExpect(status().isOk()).andExpect(header().string("X-Correlation-Id", correlation))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    private String storedStatus() {
        return jdbc.queryForObject("SELECT status FROM appointment", String.class);
    }
}
