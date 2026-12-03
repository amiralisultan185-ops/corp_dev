package kz.study.appointment.handler;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Pattern(regexp = "[\\p{L}\\p{N}_.-]{3,64}",
                message = "must be 3–64 letters, numbers, dots, underscores or hyphens") String username,
        @NotBlank @Size(min = 8, max = 72, message = "must be 8–72 characters") String password) {
    @Override
    public String toString() { return "RegisterRequest[password=<redacted>]"; }
}
