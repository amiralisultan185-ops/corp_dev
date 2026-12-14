package kz.study.appointment.domain;

public class LegalServiceNotFound extends RuntimeException {
    public LegalServiceNotFound() {
        super("legal service is unavailable");
    }
}
