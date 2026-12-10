package kz.study.appointment.domain;

public class DownstreamUnavailable extends RuntimeException {
    public DownstreamUnavailable(String message, Throwable cause) {
        super(message, cause);
    }
}
