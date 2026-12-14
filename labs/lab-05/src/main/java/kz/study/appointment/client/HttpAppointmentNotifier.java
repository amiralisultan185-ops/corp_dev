package kz.study.appointment.client;

import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.domain.AppointmentNotifier;
import kz.study.appointment.domain.AppointmentStatus;
import kz.study.appointment.domain.DownstreamRejected;
import kz.study.appointment.domain.DownstreamUnavailable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class HttpAppointmentNotifier implements AppointmentNotifier {
    private final RestClient client;

    public HttpAppointmentNotifier(@Qualifier("notificationClient") RestClient client) {
        this.client = client;
    }

    @Override
    public void statusChanged(AppointmentId id, AppointmentStatus status) {
        try {
            client.post().uri("/notifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new Notification(id.value(), status.token()))
                    .retrieve().toBodilessEntity();
        } catch (ResourceAccessException error) {
            throw new DownstreamUnavailable("downstream unavailable", error);
        } catch (RestClientResponseException error) {
            int statusCode = error.getStatusCode().value();
            if (statusCode == 429 || statusCode >= 500) {
                throw new DownstreamUnavailable("downstream " + statusCode, error);
            }
            throw new DownstreamRejected("downstream " + statusCode, error);
        }
    }

    private record Notification(UUID appointmentId, String status) { }
}
