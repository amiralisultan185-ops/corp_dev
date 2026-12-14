package kz.study.appointment.handler;

import java.util.UUID;

public record AppointmentSummary(UUID id, String businessKey, String status, String title, String client,
                                 String rejectionReason, String serviceId, String companyName) {
}
