package com.gymflex.booking;

import com.gymflex.common.InternalTokenFilter;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.MDC;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

final class HttpClients {
    private HttpClients() {}

    /** Every remote call has a deadline: a slow dependency must not exhaust our request threads. */
    static RestClient internal(RestClient.Builder builder, String baseUrl, String token) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return builder.baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader(InternalTokenFilter.HEADER, token)
                .requestInterceptor((request, body, execution) -> {
                    String id = MDC.get("correlationId");
                    if (id != null) request.getHeaders().set("X-Correlation-Id", id);
                    return execution.execute(request, body);
                })
                .build();
    }
}
