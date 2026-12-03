package kz.study.appointment.persistence;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Repository;

@Repository
@Profile("dev")
public class RegisteredAccounts {
    private final JdbcTemplate jdbc;
    private final String table;

    public RegisteredAccounts(JdbcTemplate jdbc, @Value("${spring.flyway.default-schema}") String schema) {
        if (!schema.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid account schema configuration");
        }
        this.jdbc = jdbc;
        this.table = schema + ".registered_account";
    }

    public void create(String username, String hash) {
        jdbc.update("INSERT INTO " + table + " (username, password_hash) VALUES (?, ?)", username, hash);
    }

    public UserDetails load(String username) {
        return jdbc.query("SELECT username, password_hash FROM " + table + " WHERE username = ?",
                        (row, index) -> User.withUsername(row.getString("username"))
                                .password(row.getString("password_hash")).roles("CLIENT").build(), username)
                .stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }
}
