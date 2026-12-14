package kz.study.appointment.domain;

import java.util.Optional;

public interface AppointmentRepository {
    void insert(Appointment appointment);

    int count(String businessKey);

    Optional<Appointment> findByBusinessKey(String businessKey);

    Optional<Appointment> findById(AppointmentId id);

    boolean updateStatus(AppointmentId id, AppointmentStatus expected, AppointmentStatus target);
}
