package kz.study.appointment.handler;

import kz.study.appointment.domain.AppointmentNotFound;
import kz.study.appointment.domain.DuplicateAppointment;
import kz.study.appointment.domain.InvalidAppointmentTransition;
import kz.study.appointment.config.CorrelationIdFilter;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.UUID;

@RestControllerAdvice
public class AppointmentErrorAdvice extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(AppointmentErrorAdvice.class);
    private static final String CORRELATION_HEADER = "X-Correlation-Id";

    @ExceptionHandler(RegistrationException.class)
    ResponseEntity<Object> registration(RegistrationException error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY,
                error.duplicate() ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> badCredentials(AuthenticationException error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY, HttpStatus.UNAUTHORIZED, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> forbidden(AccessDeniedException error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY, HttpStatus.FORBIDDEN, request);
    }

    @ExceptionHandler(InvalidAppointmentTransition.class)
    ResponseEntity<Object> invalidTransition(InvalidAppointmentTransition error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY, HttpStatus.CONFLICT, request);
    }

    @ExceptionHandler(AppointmentNotFound.class)
    ResponseEntity<Object> notFound(AppointmentNotFound error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY, HttpStatus.NOT_FOUND, request);
    }

    @ExceptionHandler(DuplicateAppointment.class)
    ResponseEntity<Object> duplicate(DuplicateAppointment error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY, HttpStatus.CONFLICT, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception error, WebRequest request) {
        return handleExceptionInternal(error, null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception error, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String correlationId = (String) request.getAttribute(CorrelationIdFilter.ATTRIBUTE, WebRequest.SCOPE_REQUEST);
        if (correlationId == null) {
            correlationId = request.getHeader(CORRELATION_HEADER);
        }
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        ApiError response = switch (error) {
            case RegistrationException registration -> new ApiError(
                    registration.duplicate() ? "DUPLICATE" : "VALIDATION", registration.getMessage(), correlationId);
            case AuthenticationException ignored -> new ApiError(
                    "UNAUTHENTICATED", "bad username or password", correlationId);
            case AccessDeniedException ignored -> new ApiError(
                    "FORBIDDEN", "not allowed for your role", correlationId);
            case InvalidAppointmentTransition invalid -> new ApiError(
                    "INVALID_TRANSITION", invalid.getMessage(), correlationId);
            case MethodArgumentNotValidException invalid -> new ApiError(
                    "VALIDATION", validationMessage(invalid), correlationId);
            case MethodArgumentTypeMismatchException ignored -> new ApiError(
                    "VALIDATION", "id must be a UUID", correlationId);
            case HttpMessageNotReadableException ignored -> new ApiError(
                    "VALIDATION", "body must be JSON", correlationId);
            case HttpMediaTypeNotSupportedException ignored -> new ApiError(
                    "UNSUPPORTED", "Content-Type must be application/json", correlationId);
            case AppointmentNotFound missing -> new ApiError("NOT_FOUND", missing.getMessage(), correlationId);
            case DuplicateAppointment ignored -> new ApiError(
                    "DUPLICATE", "appointment business key already exists", correlationId);
            default -> {
                if (status.is5xxServerError()) {
                    LOG.error("Unexpected error for correlationId={}", correlationId, error);
                    yield new ApiError("INTERNAL", "unexpected error", correlationId);
                }
                if (status.value() == 404) {
                    yield new ApiError("NOT_FOUND", "resource was not found", correlationId);
                }
                yield new ApiError("VALIDATION", "request could not be processed", correlationId);
            }
        };
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        return super.handleExceptionInternal(error, response, responseHeaders, status, request);
    }

    private String validationMessage(MethodArgumentNotValidException error) {
        return error.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + " " + field.getDefaultMessage())
                .sorted()
                .findFirst()
                .orElse("invalid appointment request");
    }
}
