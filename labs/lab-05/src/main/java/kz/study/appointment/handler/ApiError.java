package kz.study.appointment.handler;

public record ApiError(String code, String message, String correlationId) {
}
