package kz.study.appointment.handler;

import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.domain.AppointmentNotFound;
import kz.study.appointment.domain.AppointmentRule;
import kz.study.appointment.domain.AppointmentStatus;
import kz.study.appointment.domain.Appointment;
import kz.study.appointment.domain.AppointmentNotifier;
import kz.study.appointment.domain.AppointmentRepository;
import kz.study.appointment.domain.DuplicateAppointment;
import kz.study.appointment.domain.InvalidAppointmentTransition;
import kz.study.appointment.domain.DownstreamRejected;
import kz.study.appointment.domain.DownstreamUnavailable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import kz.study.appointment.persistence.AppointmentRequests;
import java.util.List;

@Service
public class AppointmentService {
    private static final Logger LOG = LoggerFactory.getLogger(AppointmentService.class);
    private final AppointmentRule rules;
    private final AppointmentNotifier notifier;
    private final AppointmentRepository appointments;
    private final AppointmentRequests requests;
    private final kz.study.appointment.domain.LegalCatalog catalog;

    public AppointmentService(AppointmentRule rules, AppointmentNotifier notifier,
                              AppointmentRepository appointments, AppointmentRequests requests,
                              kz.study.appointment.domain.LegalCatalog catalog) {
        this.rules = rules;
        this.notifier = notifier;
        this.appointments = appointments;
        this.requests = requests;
        this.catalog = catalog;
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENT')")
    public Appointment requestLegalService(AppointmentId id, String businessKey, String serviceId, String client) {
        var service = catalog.findPublished(serviceId)
                .orElseThrow(kz.study.appointment.domain.LegalServiceNotFound::new);
        Appointment appointment = register(id, businessKey, service.appointmentTitle());
        requests.assign(id, client);
        requests.attachService(id, service.id());
        return appointment;
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENT')")
    public Appointment request(AppointmentId id, String businessKey, String title, String client) {
        Appointment appointment = register(id, businessKey, title);
        requests.assign(id, client);
        return appointment;
    }

    @Transactional(readOnly = true)
    public Appointment getFor(AppointmentId id, String client, boolean staff) {
        if (!requests.active(id)) throw new AppointmentNotFound(id);
        if (!staff && !requests.owns(id, client)) throw new AppointmentNotFound(id);
        return get(id);
    }

    @Transactional(readOnly = true)
    public List<AppointmentSummary> listFor(String client, boolean staff) {
        return requests.list(client, staff);
    }

    public AppointmentStatus move(AppointmentId appointmentId, AppointmentStatus from, AppointmentStatus to) {
        rules.check(appointmentId, from, to);
        notifier.statusChanged(appointmentId, to);
        return to;
    }

    @Transactional
    public Appointment register(AppointmentId id, String businessKey, String title) {
        Appointment appointment = new Appointment(id, businessKey,
                new AppointmentStatus.Requested(), title);
        try {
            appointments.insert(appointment);
        } catch (DuplicateKeyException ex) {
            throw new DuplicateAppointment(businessKey, ex);
        }
        return appointment;
    }

    @Transactional(readOnly = true)
    public Appointment get(AppointmentId id) {
        return appointments.findById(id).orElseThrow(() -> new AppointmentNotFound(id));
    }

    @Transactional
    @PreAuthorize("hasRole('STAFF')")
    public Appointment confirm(AppointmentId id, String actor) {
        return transition(id, new AppointmentStatus.Confirmed(), actor);
    }

    @Transactional
    @PreAuthorize("hasRole('STAFF')")
    public Appointment reject(AppointmentId id, String reason, String actor) {
        Appointment rejected = transition(id, new AppointmentStatus.Rejected(), actor);
        requests.rejectionDetails(id, reason.trim(), actor);
        return rejected;
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENT')")
    public void deleteOwn(AppointmentId id, String client) {
        getFor(id, client, false);
        if (!requests.deleteOwn(id, client)) {
            throw new InvalidAppointmentTransition("only requested or rejected appointments can be deleted");
        }
        LOG.info("Appointment {} deleted", id.value());
    }

    @Transactional(readOnly = true)
    public String rejectionReason(AppointmentId id) { return requests.rejectionReason(id); }

    private Appointment transition(AppointmentId id, AppointmentStatus target, String actor) {
        if (!requests.active(id)) throw new AppointmentNotFound(id);
        Appointment current = appointments.findById(id).orElseThrow(() -> new AppointmentNotFound(id));
        if (target instanceof AppointmentStatus.Confirmed && current.status().equals(target)) {
            return current;
        }
        try {
            rules.check(id, current.status(), target);
        } catch (IllegalStateException forbidden) {
            throw new InvalidAppointmentTransition("appointment cannot move from "
                    + current.status().token() + " to " + target.token());
        }
        if (!appointments.updateStatus(id, current.status(), target)) {
            throw new InvalidAppointmentTransition("appointment status changed; read it and try again");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    notifier.statusChanged(id, target);
                    LOG.info("Appointment {} moved to {}; notifier completed", id.value(), target.token());
                } catch (DownstreamUnavailable | DownstreamRejected error) {
                    LOG.info("Appointment {} moved to {}; notifier failed: {}",
                            id.value(), target.token(), error.getClass().getSimpleName());
                }
            }
        });
        return new Appointment(current.id(), current.businessKey(), target, current.title());
    }

    // Both INSERTs belong to this one transaction, entered through the Spring proxy.
    @Transactional
    public void insertTwice(String businessKey) {
        try {
            appointments.insert(new Appointment(AppointmentId.newId(), businessKey,
                    new AppointmentStatus.Requested(), "First appointment"));
            appointments.insert(new Appointment(AppointmentId.newId(), businessKey,
                    new AppointmentStatus.Requested(), "Duplicate appointment"));
        } catch (DuplicateKeyException ex) {
            throw new DuplicateAppointment(businessKey, ex);
        }
    }

    public int count(String businessKey) {
        return appointments.count(businessKey);
    }
}
