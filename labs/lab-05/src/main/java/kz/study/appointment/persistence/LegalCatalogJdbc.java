package kz.study.appointment.persistence;

import kz.study.appointment.domain.LegalCatalog;
import kz.study.appointment.domain.LegalCompany;
import kz.study.appointment.domain.LegalService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Repository
public class LegalCatalogJdbc implements LegalCatalog {
    private final JdbcTemplate jdbc;
    private final String schema;
    private final RowMapper<LegalService> mapper = (row, index) -> new LegalService(
            row.getString("id"), row.getString("title"), row.getString("category"),
            row.getString("description"), row.getInt("price_from"), row.getString("format"),
            row.getString("duration"), Arrays.asList(row.getString("included_items").split("\\|")),
            new LegalCompany(row.getString("company_id"), row.getString("company_name"),
                    row.getString("initials"), row.getString("city"), row.getString("company_description")),
            row.getBoolean("published"));

    public LegalCatalogJdbc(JdbcTemplate jdbc, @Value("${spring.flyway.default-schema}") String schema) {
        if (!schema.matches("[A-Za-z_][A-Za-z0-9_]*")) throw new IllegalArgumentException("Invalid schema");
        this.jdbc = jdbc;
        this.schema = schema;
    }

    private String select() {
        return "SELECT s.*, c.name AS company_name, c.initials, c.city, c.description AS company_description"
                + " FROM " + schema + ".legal_service s JOIN " + schema + ".legal_company c ON c.id=s.company_id";
    }

    @Override
    public List<LegalService> list(boolean includeHidden) {
        return jdbc.query(select() + (includeHidden ? "" : " WHERE s.published=true") + " ORDER BY s.display_order, s.id", mapper);
    }

    @Override
    public Optional<LegalService> findPublished(String id) {
        // Booking holds this shared lock until commit; hiding a service cannot race the check.
        return jdbc.query(select() + " WHERE s.id=? AND s.published=true FOR SHARE OF s", mapper, id)
                .stream().findFirst();
    }

    @Override
    public Optional<LegalService> setPublished(String id, boolean published) {
        if (jdbc.update("UPDATE " + schema + ".legal_service SET published=? WHERE id=?", published, id) == 0) {
            return Optional.empty();
        }
        return jdbc.query(select() + " WHERE s.id=?", mapper, id).stream().findFirst();
    }
}
