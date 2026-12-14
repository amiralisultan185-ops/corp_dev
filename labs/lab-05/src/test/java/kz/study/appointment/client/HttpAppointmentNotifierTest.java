package kz.study.appointment.client;

import com.sun.net.httpserver.HttpServer;
import kz.study.appointment.config.DownstreamProperties;
import kz.study.appointment.domain.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

// Real sockets; no Spring context, database, extra server jar or mocked transport.
class HttpAppointmentNotifierTest {
    private HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<String> correlation = new AtomicReference<>();
    private final AtomicReference<String> payload = new AtomicReference<>();

    private HttpAppointmentNotifier client(int response, long delay, Duration timeout) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(executor);
        server.createContext("/notifications", exchange -> {
            calls.incrementAndGet();
            correlation.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
            payload.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(delay);
                exchange.sendResponseHeaders(response, -1);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();
        var properties = new DownstreamProperties(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), timeout);
        return new HttpAppointmentNotifier(DownstreamClientConfig.downstream(RestClient.builder(), properties));
    }

    @AfterEach
    void stopServerAndClearMdc() {
        MDC.clear();
        if (server != null) server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void oneSecondServerTimesOutAtTwoHundredMilliseconds() throws Exception {
        var notifier = client(204, 1000, Duration.ofMillis(200));
        assertThrows(DownstreamUnavailable.class, () -> notifier.statusChanged(
                AppointmentId.newId(), new AppointmentStatus.Confirmed()));
        assertEquals(1, calls.get());
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 500, 503, 504})
    void unavailableStatusAttemptsExactlyOnePost(int response) throws Exception {
        var notifier = client(response, 0, Duration.ofSeconds(2));
        assertThrows(DownstreamUnavailable.class, () -> notifier.statusChanged(
                AppointmentId.newId(), new AppointmentStatus.Confirmed()));
        assertEquals(1, calls.get());
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 404, 409})
    void otherClientErrorsAreRejectedWithoutRetry(int response) throws Exception {
        var notifier = client(response, 0, Duration.ofSeconds(2));
        assertThrows(DownstreamRejected.class, () -> notifier.statusChanged(
                AppointmentId.newId(), new AppointmentStatus.Confirmed()));
        assertEquals(1, calls.get());
    }

    @Test
    void sendsTheSameCorrelationIdAndOnlyResourceIdAndStatus() throws Exception {
        var notifier = client(204, 0, Duration.ofSeconds(2));
        var id = AppointmentId.newId();
        MDC.put("correlationId", "apt-4421");
        notifier.statusChanged(id, new AppointmentStatus.Confirmed());
        assertEquals(1, calls.get());
        assertEquals("apt-4421", correlation.get());
        assertEquals("{\"appointmentId\":\"" + id.value() + "\",\"status\":\"CONFIRMED\"}", payload.get());
    }
}
