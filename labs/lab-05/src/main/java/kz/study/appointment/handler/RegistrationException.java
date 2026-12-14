package kz.study.appointment.handler;

public class RegistrationException extends RuntimeException {
    private final boolean duplicate;
    public RegistrationException(boolean duplicate, String message) {
        super(message);
        this.duplicate = duplicate;
    }
    public boolean duplicate() { return duplicate; }
}
