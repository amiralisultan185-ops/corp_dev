package kz.study.appointment.client;

import kz.study.appointment.config.CorrelationIdFilter;
import kz.study.appointment.config.DownstreamProperties;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class DownstreamClientConfig {
    @Bean
    RestClient notificationClient(RestClient.Builder builder, DownstreamProperties properties) {
        return downstream(builder, properties);
    }

    public static RestClient downstream(RestClient.Builder builder, DownstreamProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        return builder.baseUrl(properties.baseUrl().toString())
                .requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    String id = MDC.get("correlationId");
                    if (id != null) request.getHeaders().set(CorrelationIdFilter.HEADER, id);
                    return execution.execute(request, body);
                })
                .build();
    }
}
