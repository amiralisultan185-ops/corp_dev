package kz.study.appointment.domain;

import java.util.List;

/** Public catalog information only: no client files or company internals. */
public record LegalService(String id, String title, String category, String description,
                           int priceFrom, String format, String duration, List<String> includes,
                           LegalCompany company, boolean published) {
    public LegalService {
        includes = List.copyOf(includes);
    }

    public String appointmentTitle() {
        return title + " · " + company.name();
    }
}
