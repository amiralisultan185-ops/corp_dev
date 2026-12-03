package kz.study.appointment.handler;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectAppointmentRequest(@NotBlank @Size(max = 500) String reason) {
}
