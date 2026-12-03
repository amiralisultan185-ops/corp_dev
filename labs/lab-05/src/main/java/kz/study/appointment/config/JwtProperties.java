package kz.study.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

@ConfigurationProperties("app.jwt")
public record JwtProperties(String issuer, String secret) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("app.jwt.issuer is required");
        }
        if (secret == null || secret.length() < 32
                || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("app.jwt.secret must contain at least 32 characters and 32 UTF-8 bytes");
        }
    }

    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + ", secret=<redacted>]";
    }
}
