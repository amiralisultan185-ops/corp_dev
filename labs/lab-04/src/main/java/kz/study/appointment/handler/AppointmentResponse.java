package kz.study.appointment.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import kz.study.appointment.domain.Appointment;

import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        String businessKey,
        @Schema(allowableValues = {"REQUESTED", "CONFIRMED", "COMPLETED"}) String status,
        String title
) {
    static AppointmentResponse from(Appointment appointment) {
        return new AppointmentResponse(appointment.id().value(), appointment.businessKey(),
                appointment.status().token(), appointment.title());
    }
}
