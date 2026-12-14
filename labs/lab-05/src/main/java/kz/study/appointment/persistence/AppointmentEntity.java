package kz.study.appointment.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import kz.study.appointment.domain.Appointment;
import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.domain.AppointmentStatus;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "appointment")
public class AppointmentEntity {
    @Id
    private UUID id;

    @Column(name = "business_key", nullable = false, unique = true, columnDefinition = "text")
    private String businessKey;

    @Column(nullable = false, columnDefinition = "text")
    private String status;

    @Column(nullable = false, columnDefinition = "text")
    private String title;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    // PostgreSQL supplies the timestamp through DEFAULT now().
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected AppointmentEntity() {
        // Required by JPA; field access is selected by @Id on the field.
    }

    static AppointmentEntity fromDomain(Appointment appointment) {
        AppointmentEntity entity = new AppointmentEntity();
        entity.id = appointment.id().value();
        entity.businessKey = appointment.businessKey();
        entity.status = appointment.status().token();
        entity.title = appointment.title();
        return entity;
    }

    Appointment toDomain() {
        return new Appointment(new AppointmentId(id), businessKey, statusFromText(status), title);
    }

    static AppointmentStatus statusFromText(String status) {
        return switch (status) {
            case "REQUESTED" -> new AppointmentStatus.Requested();
            case "CONFIRMED" -> new AppointmentStatus.Confirmed();
            case "COMPLETED" -> new AppointmentStatus.Completed();
            case "REJECTED" -> new AppointmentStatus.Rejected();
            default -> throw new IllegalArgumentException("Unknown appointment status: " + status);
        };
    }
}
