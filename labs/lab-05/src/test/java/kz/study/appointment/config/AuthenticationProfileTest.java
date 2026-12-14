package kz.study.appointment.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import kz.study.appointment.persistence.RegisteredAccounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AuthenticationProfileTest {
    private static final String HASH = PasswordEncoderFactories.createDelegatingPasswordEncoder().encode("test-server-password");
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(AuthenticationConfig.class, DevUsersConfig.class, ProdAuthConfig.class, JwtConfig.class)
            .withBean(RegisteredAccounts.class, () -> {
                RegisteredAccounts accounts = mock(RegisteredAccounts.class);
                when(accounts.load(anyString())).thenThrow(new UsernameNotFoundException("unknown account"));
                return accounts;
            })
            .withPropertyValues("app.jwt.issuer=appointment", "spring.profiles.active=prod",
                    "app.jwt.secret=test-only-production-config-key-at-least-32-bytes");

    private ApplicationContextRunner configured() {
        return context.withPropertyValues(
                "app.production-auth.client.username=server-client", "app.production-auth.client.password-hash=" + HASH,
                "app.production-auth.staff.username=server-staff", "app.production-auth.staff.password-hash=" + HASH,
                "app.production-auth.admin.username=server-admin", "app.production-auth.admin.password-hash=" + HASH);
    }

    @Test
    void prodAuthenticatesConfiguredAccountsAndKeepsRolesSeparate() {
        configured().run(app -> {
            assertThat(app).hasNotFailed().doesNotHaveBean(InMemoryUserDetailsManager.class).doesNotHaveBean("devUsers");
            AuthenticationManager manager = app.getBean(AuthenticationManager.class);
            for (String role : new String[]{"CLIENT", "STAFF", "ADMIN", "CLIENT"}) {
                var identity = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                        "server-" + role.toLowerCase(), "test-server-password"));
                assertEquals("server-" + role.toLowerCase(), identity.getName());
                assertThat(identity.getAuthorities()).extracting("authority").containsExactly("ROLE_" + role);
            }
        });
    }

    @Test
    void prodRejectsWrongPasswordUnknownUserAndClassroomCredentials() {
        configured().run(app -> {
            AuthenticationManager manager = app.getBean(AuthenticationManager.class);
            for (String[] credentials : new String[][]{{"server-client", "wrong-password"},
                    {"unknown", "test-server-password"}, {"client", "client-dev"},
                    {"employee", "employee-dev"}, {"admin", "admin-dev"}}) {
                assertThrows(BadCredentialsException.class, () -> manager.authenticate(
                        UsernamePasswordAuthenticationToken.unauthenticated(credentials[0], credentials[1])));
            }
        });
    }

    @Test
    void missingProductionAccountsFailStartupInsteadOfServingAnUnusableLogin() {
        context.run(app -> {
            assertThat(app).hasFailed();
            assertThat(app.getStartupFailure()).hasStackTraceContaining("configure the CLIENT, STAFF and ADMIN production accounts");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"{noop}password", "plain-password", "{bcrypt}not-a-hash"})
    void productionRejectsPlaintextNoopAndMalformedHashes(String invalid) {
        configured().withPropertyValues("app.production-auth.client.password-hash=" + invalid)
                .run(app -> {
                    assertThat(app).hasFailed();
                    assertThat(app.getStartupFailure()).hasStackTraceContaining("production password hash must use {bcrypt}");
                });
    }

    @Test
    void duplicatedProductionUsernamesFailStartup() {
        configured().withPropertyValues("app.production-auth.admin.username=server-client")
                .run(app -> {
                    assertThat(app).hasFailed();
                    assertThat(app.getStartupFailure()).hasStackTraceContaining("production account usernames must be different");
                });
    }

    @Test
    void shortSecretPreventsStartup() {
        configured().withPropertyValues("app.jwt.secret=secret").run(app -> {
            assertThat(app).hasFailed();
            assertThat(app.getStartupFailure()).hasRootCauseInstanceOf(IllegalArgumentException.class)
                    .hasStackTraceContaining("at least 32 characters");
        });
    }

    @Test
    void configurationToStringDoesNotRevealHashes() {
        var account = new ProductionAuthProperties.Account("server-user", HASH);
        var properties = new ProductionAuthProperties(account,
                new ProductionAuthProperties.Account("server-staff", HASH),
                new ProductionAuthProperties.Account("server-admin", HASH));
        assertFalse(properties.toString().contains(HASH));
        assertTrue(properties.toString().contains("<redacted>"));
    }
}
