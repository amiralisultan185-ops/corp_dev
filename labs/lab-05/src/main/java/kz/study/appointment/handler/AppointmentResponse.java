package kz.study.appointment.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import kz.study.appointment.domain.Appointment;

import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        String businessKey,
        @Schema(allowableValues = {"REQUESTED", "CONFIRMED", "COMPLETED", "REJECTED"}) String status,
        String title,
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        String rejectionReason
) {
    static AppointmentResponse from(Appointment appointment) {
        return new AppointmentResponse(appointment.id().value(), appointment.businessKey(),
                appointment.status().token(), appointment.title(), null);
    }

    static AppointmentResponse rejected(kz.study.appointment.domain.Appointment appointment, String reason) {
        return new AppointmentResponse(appointment.id().value(), appointment.businessKey(),
                appointment.status().token(), appointment.title(), reason);
    }
}
