package kz.study.appointment.persistence;

import kz.study.appointment.domain.AppointmentId;
import kz.study.appointment.handler.AppointmentSummary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class AppointmentRequests {
    private final JdbcTemplate jdbc;
    private final String schema;
    public AppointmentRequests(JdbcTemplate jdbc, @Value("${spring.flyway.default-schema}") String schema) {
        if (!schema.matches("[A-Za-z_][A-Za-z0-9_]*")) throw new IllegalArgumentException("Invalid schema");
        this.jdbc = jdbc;
        this.schema = schema;
    }
    public void assign(AppointmentId id, String client) {
        jdbc.update("INSERT INTO " + schema + ".appointment_request_owner (appointment_id, client_username) VALUES (?, ?)",
                id.value(), client);
    }
    public boolean owns(AppointmentId id, String client) {
        return jdbc.queryForObject("SELECT count(*) FROM " + schema
                + ".appointment_request_owner WHERE appointment_id=? AND client_username=?", Integer.class, id.value(), client) == 1;
    }
    public void attachService(AppointmentId id, String serviceId) {
        jdbc.update("UPDATE " + schema + ".appointment SET legal_service_id=? WHERE id=?", serviceId, id.value());
    }

    public kz.study.appointment.handler.CatalogOverview overview(long services, long published) {
        return jdbc.queryForObject("SELECT count(*) AS total, count(*) FILTER (WHERE status='REQUESTED') AS requested,"
                + " count(*) FILTER (WHERE status='CONFIRMED') AS confirmed, count(*) FILTER (WHERE status='REJECTED') AS rejected"
                + " FROM " + schema + ".appointment WHERE deleted_at IS NULL", (row, index) ->
                new kz.study.appointment.handler.CatalogOverview(services, published, row.getLong("total"),
                        row.getLong("requested"), row.getLong("confirmed"), row.getLong("rejected")));
    }
    public List<AppointmentSummary> list(String client, boolean staff) {
        String sql = "SELECT a.id, a.business_key, a.status, a.title, a.rejection_reason, o.client_username, a.legal_service_id, c.name AS company_name FROM " + schema
                + ".appointment a LEFT JOIN " + schema + ".appointment_request_owner o ON o.appointment_id=a.id"
                + " LEFT JOIN " + schema + ".legal_service s ON s.id=a.legal_service_id"
                + " LEFT JOIN " + schema + ".legal_company c ON c.id=s.company_id"
                + " WHERE a.deleted_at IS NULL" + (staff ? "" : " AND o.client_username=?") + " ORDER BY a.created_at DESC, a.id";
        Object[] args = staff ? new Object[0] : new Object[]{client};
        return jdbc.query(sql, (row, index) -> new AppointmentSummary(row.getObject("id", UUID.class),
                row.getString("business_key"), row.getString("status"), row.getString("title"),
                row.getString("client_username"), row.getString("rejection_reason"),
                row.getString("legal_service_id"), row.getString("company_name")), args);
    }

    public boolean active(AppointmentId id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + schema
                + ".appointment WHERE id=? AND deleted_at IS NULL", Integer.class, id.value()) == 1;
    }

    public String rejectionReason(AppointmentId id) {
        return jdbc.queryForObject("SELECT rejection_reason FROM " + schema + ".appointment WHERE id=?", String.class, id.value());
    }

    public void rejectionDetails(AppointmentId id, String reason, String employee) {
        jdbc.update("UPDATE " + schema + ".appointment SET rejection_reason=?, rejected_by=? WHERE id=?",
                reason, employee, id.value());
    }

    public boolean deleteOwn(AppointmentId id, String client) {
        return jdbc.update("UPDATE " + schema + ".appointment SET deleted_at=now() WHERE id=?"
                + " AND deleted_at IS NULL AND status IN ('REQUESTED','REJECTED') AND EXISTS (SELECT 1 FROM "
                + schema + ".appointment_request_owner o WHERE o.appointment_id=? AND o.client_username=?)",
                id.value(), id.value(), client) == 1;
    }
}
