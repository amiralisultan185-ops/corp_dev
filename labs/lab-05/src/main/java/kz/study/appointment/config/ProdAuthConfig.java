package kz.study.appointment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;

@Configuration(proxyBeanMethods = false)
@Profile("!dev")
public class ProdAuthConfig {
    @Bean
    AuthenticationManager authenticationManager() {
        // This lab has no production identity store. Never fall back to dev users.
        return authentication -> { throw new BadCredentialsException("bad username or password"); };
    }
}
