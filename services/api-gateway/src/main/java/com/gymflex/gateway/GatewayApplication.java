package com.gymflex.gateway;

import java.net.InetSocketAddress;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** First line of authorization. Every service still validates the token and ownership itself. */
@EnableWebFluxSecurity
@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    ReactiveJwtDecoder jwtDecoder(@Value("${gymflex.jwks-uri}") String uri) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(uri).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("https://auth.gymflex.local"));
        return decoder;
    }

    @Bean
    SecurityWebFilterChain security(ServerHttpSecurity http) {
        var converter = new ReactiveJwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> Flux.just(
                new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role"))));
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)   // bearer tokens; the cookie endpoints are guarded in auth-service
                .cors(c -> {})
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(r -> r.policy(org.springframework.security.web.server.header
                                .ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy.NO_REFERRER)))
                .authorizeExchange(a -> a
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/api/auth/**", "/actuator/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/gyms/**", "/api/facilities", "/api/locations/**", "/api/availability").permitAll()
                        .pathMatchers("/api/admin/**").hasRole("ADMIN")
                        .pathMatchers("/api/owner/**").hasRole("OWNER")
                        .pathMatchers("/api/bookings/**").hasRole("CUSTOMER")
                        .anyExchange().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
                .build();
    }

    /** Assigns the correlation ID at the edge so one request can be followed across services. */
    @Bean
    GlobalFilter correlationId() {
        return (exchange, chain) -> {
            String given = exchange.getRequest().getHeaders().getFirst("X-Correlation-Id");
            String id = given != null && given.matches("[A-Za-z0-9-]{8,64}") ? given : UUID.randomUUID().toString();
            var request = exchange.getRequest().mutate().headers(h -> h.set("X-Correlation-Id", id)).build();
            return chain.filter(exchange.mutate().request(request).build());
        };
    }

    @Bean
    KeyResolver clientKey(@Value("${gymflex.trust-real-ip}") boolean trustRealIp) {
        return exchange -> {
            if (trustRealIp) {
                String real = exchange.getRequest().getHeaders().getFirst("X-Real-IP");
                if (real != null) return Mono.just(real);
            }
            InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
            return Mono.just(remote == null ? "unknown" : remote.getAddress().getHostAddress());
        };
    }
}
