package kz.study.appointment.domain;

public class InvalidAppointmentTransition extends RuntimeException {
    public InvalidAppointmentTransition(String message) {
        super(message);
    }
}
