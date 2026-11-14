package kz.study.appointment.persistence;

import kz.study.appointment.domain.Appointment;
import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.domain.AppointmentRepository;
import kz.study.appointment.domain.AppointmentStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class AppointmentJdbc implements AppointmentRepository {
    private final JdbcTemplate jdbc;

    public AppointmentJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(Appointment appointment) {
        jdbc.update("""
                INSERT INTO appointment (id, business_key, status, title)
                VALUES (?, ?, ?, ?)
                """, appointment.id().value(), appointment.businessKey(),
                statusToText(appointment.status()), appointment.title());
    }

    @Override
    public int count(String businessKey) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM appointment WHERE business_key = ?",
                Integer.class, businessKey);
        return count == null ? 0 : count;
    }

    @Override
    public Optional<Appointment> findByBusinessKey(String businessKey) {
        return jdbc.query("""
                SELECT id, business_key, status, title FROM appointment
                WHERE business_key = ?
                """, (row, number) -> new Appointment(
                new AppointmentId(row.getObject("id", UUID.class)),
                row.getString("business_key"),
                statusFromText(row.getString("status")),
                row.getString("title")), businessKey).stream().findFirst();
    }

    static String statusToText(AppointmentStatus status) {
        return switch (status) {
            case AppointmentStatus.Requested ignored -> "REQUESTED";
            case AppointmentStatus.Confirmed ignored -> "CONFIRMED";
            case AppointmentStatus.Completed ignored -> "COMPLETED";
        };
    }

    static AppointmentStatus statusFromText(String status) {
        return switch (status) {
            case "REQUESTED" -> new AppointmentStatus.Requested();
            case "CONFIRMED" -> new AppointmentStatus.Confirmed();
            case "COMPLETED" -> new AppointmentStatus.Completed();
            default -> throw new IllegalArgumentException("Unknown appointment status: " + status);
        };
    }
}
