package kz.study.appointment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import kz.study.appointment.persistence.RegisteredAccounts;

@Configuration(proxyBeanMethods = false)
@Profile("dev")
public class DevUsersConfig {
    @Bean
    InMemoryUserDetailsManager devUsers(PasswordEncoder encoder) {
        // Classroom credentials only; the manager stores BCrypt hashes.
        return new InMemoryUserDetailsManager(
                User.withUsername("client").password(encoder.encode("client-dev"))
                        .roles("CLIENT").build(),
                User.withUsername("employee").password(encoder.encode("employee-dev"))
                        .roles("STAFF").build(),
                User.withUsername("admin").password(encoder.encode("admin-dev"))
                        .roles("ADMIN").build());
    }

    @Bean
    AuthenticationManager authenticationManager(InMemoryUserDetailsManager users, PasswordEncoder encoder,
                                                RegisteredAccounts accounts) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(username -> users.userExists(username)
                ? users.loadUserByUsername(username) : accounts.load(username));
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }
}
