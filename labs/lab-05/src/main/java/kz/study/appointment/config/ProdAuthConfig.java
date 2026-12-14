package kz.study.appointment.config;

import kz.study.appointment.persistence.RegisteredAccounts;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

@Configuration(proxyBeanMethods = false)
@Profile("!dev")
@EnableConfigurationProperties(ProductionAuthProperties.class)
public class ProdAuthConfig {
    @Bean
    UserDetailsService productionUsers(ProductionAuthProperties properties, RegisteredAccounts registeredAccounts) {
        Map<String, UserDetails> accounts = Map.of(
                properties.client().username(), user(properties.client(), "CLIENT"),
                properties.staff().username(), user(properties.staff(), "STAFF"),
                properties.admin().username(), user(properties.admin(), "ADMIN"));
        return username -> {
            UserDetails user = accounts.get(username);
            if (user == null) return registeredAccounts.load(username);
            // ProviderManager erases credentials on the authenticated principal.
            // Return a copy so a successful login cannot erase the stored hash.
            return User.withUserDetails(user).build();
        };
    }

    private UserDetails user(ProductionAuthProperties.Account account, String role) {
        return User.withUsername(account.username()).password(account.passwordHash()).roles(role).build();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService productionUsers, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(productionUsers);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }
}
