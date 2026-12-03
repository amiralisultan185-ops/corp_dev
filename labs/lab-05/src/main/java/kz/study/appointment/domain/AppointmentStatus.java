package kz.study.appointment.domain;

public sealed interface AppointmentStatus permits AppointmentStatus.Requested, AppointmentStatus.Confirmed, AppointmentStatus.Completed, AppointmentStatus.Rejected {
    record Requested() implements AppointmentStatus{}
    record Confirmed() implements AppointmentStatus{}
    record Completed() implements AppointmentStatus{}
    record Rejected() implements AppointmentStatus{}

    default String token() {
        return switch (this) {
            case Requested ignored -> "REQUESTED";
            case Confirmed ignored -> "CONFIRMED";
            case Completed ignored -> "COMPLETED";
            case Rejected ignored -> "REJECTED";
        };
    }
}
