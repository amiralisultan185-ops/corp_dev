package kz.study.appointment.domain;

public class AppointmentNotFound extends RuntimeException {
    public AppointmentNotFound(AppointmentId id) {
        super("Appointment " + id.value() + " was not found");
    }
}
