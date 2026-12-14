package kz.study.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

/** Server demo identities are supplied by the operator, independently of dev users. */
@ConfigurationProperties("app.production-auth")
public record ProductionAuthProperties(Account client, Account staff, Account admin) {
    public ProductionAuthProperties {
        if (client == null || staff == null || admin == null) {
            throw new IllegalArgumentException("configure the CLIENT, STAFF and ADMIN production accounts");
        }
        var usernames = List.of(client.username(), staff.username(), admin.username());
        if (new HashSet<>(usernames).size() != usernames.size()) {
            throw new IllegalArgumentException("production account usernames must be different");
        }
    }

    public record Account(String username, String passwordHash) {
        private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{2,63}");
        private static final Pattern BCRYPT = Pattern.compile("\\{bcrypt}\\$2[aby]\\$1[0-5]\\$[./A-Za-z0-9]{53}");

        public Account {
            if (username == null || !USERNAME.matcher(username).matches()) {
                throw new IllegalArgumentException("production username must contain 3-64 safe characters");
            }
            if (passwordHash == null || !BCRYPT.matcher(passwordHash).matches()) {
                throw new IllegalArgumentException("production password hash must use {bcrypt} with cost 10-15");
            }
        }

        @Override
        public String toString() {
            return "Account[username=" + username + ", passwordHash=<redacted>]";
        }
    }
}
