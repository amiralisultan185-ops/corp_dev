package kz.study.appointment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(AuthenticationConfig.class)
public class SecurityConfig {
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, SecurityErrorHandlers errors) throws Exception {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter jwt = new JwtAuthenticationConverter();
        jwt.setJwtGrantedAuthoritiesConverter(roles);

        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rules -> rules
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/info").permitAll()
                        // These endpoints are not exposed; let MVC return 404 for everyone.
                        .requestMatchers(HttpMethod.GET, "/actuator/metrics", "/actuator/env", "/actuator/heapdump", "/actuator/beans", "/actuator/shutdown").permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/appointments", "/admin", "/index.html", "/auth.css", "/marketplace.css", "/auth.js").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/catalog").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // The narrow locked rule MUST precede the general API rule.
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments/*/confirm").hasRole("STAFF")
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments/*/reject").hasRole("STAFF")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/appointments/*").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments").hasRole("CLIENT")
                        .requestMatchers("/api/v1/**").hasAnyRole("CLIENT", "STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/me").hasAnyRole("CLIENT", "STAFF", "ADMIN")
                        .anyRequest().denyAll())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .oauth2ResourceServer(resource -> resource
                        .jwt(config -> config.jwtAuthenticationConverter(jwt))
                        .authenticationEntryPoint(errors).accessDeniedHandler(errors));
        return http.build();
    }
}
