package kz.study.appointment.domain;

import java.util.List;
import java.util.Optional;

public interface LegalCatalog {
    List<LegalService> list(boolean includeHidden);
    Optional<LegalService> findPublished(String id);
    Optional<LegalService> setPublished(String id, boolean published);
}
