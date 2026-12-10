package kz.study.appointment.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {
    public static final String HEADER = "X-Correlation-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String id = clean(request.getHeader(HEADER));
        response.setHeader(HEADER, id);
        MDC.put("correlationId", id);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.clear();
        }
    }

    static String clean(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > 64
                || raw.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c))) {
            return UUID.randomUUID().toString();
        }
        return raw;
    }

    public static String correlation() {
        String id = MDC.get("correlationId");
        return id == null || id.isBlank() ? "missing" : id;
    }
}
