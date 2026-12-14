package kz.study.appointment.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAppointmentRequest(
        @NotBlank(message = "must not be blank")
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String businessKey,

        @NotBlank(message = "must not be blank")
        @Size(max = 120, message = "size must be between {min} and {max}")
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String title
) {
}
