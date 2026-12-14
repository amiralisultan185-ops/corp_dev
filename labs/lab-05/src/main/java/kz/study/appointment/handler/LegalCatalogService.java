package kz.study.appointment.handler;

import kz.study.appointment.domain.LegalCatalog;
import kz.study.appointment.domain.LegalService;
import kz.study.appointment.domain.LegalServiceNotFound;
import kz.study.appointment.persistence.AppointmentRequests;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LegalCatalogService {
    private final LegalCatalog catalog;
    private final AppointmentRequests requests;

    public LegalCatalogService(LegalCatalog catalog, AppointmentRequests requests) {
        this.catalog = catalog;
        this.requests = requests;
    }

    @Transactional(readOnly = true)
    public List<LegalService> published() { return catalog.list(false); }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<LegalService> all() { return catalog.list(true); }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public LegalService publish(String id, boolean published) {
        return catalog.setPublished(id, published).orElseThrow(LegalServiceNotFound::new);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogOverview overview() {
        var services = catalog.list(true);
        return requests.overview(services.size(), services.stream().filter(LegalService::published).count());
    }
}
