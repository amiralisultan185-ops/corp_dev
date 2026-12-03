package kz.study.appointment.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthenticationProfileTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(AuthenticationConfig.class, DevUsersConfig.class, ProdAuthConfig.class,
                    JwtConfig.class).withPropertyValues("app.jwt.issuer=appointment");

    @Test
    void prodHasNoDevAccountsAndRejectsTheClassroomCredentials() {
        context.withPropertyValues("spring.profiles.active=prod",
                "app.jwt.secret=test-only-production-config-key-at-least-32-bytes").run(app -> {
            assertThat(app).hasNotFailed().doesNotHaveBean(InMemoryUserDetailsManager.class);
            AuthenticationManager manager = app.getBean(AuthenticationManager.class);
            assertThrows(BadCredentialsException.class, () -> manager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated("client", "client-dev")));
        });
    }

    @Test
    void shortSecretPreventsStartup() {
        context.withPropertyValues("spring.profiles.active=prod", "app.jwt.secret=secret").run(app -> {
            assertThat(app).hasFailed();
            assertThat(app.getStartupFailure()).hasRootCauseInstanceOf(IllegalArgumentException.class)
                    .hasStackTraceContaining("at least 32 characters");
        });
    }
}
