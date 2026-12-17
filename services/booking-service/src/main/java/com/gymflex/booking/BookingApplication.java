package com.gymflex.booking;

import com.gymflex.common.SecuritySupport;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@EnableScheduling
@SpringBootApplication(scanBasePackages = "com.gymflex")
public class BookingApplication {
    public static void main(String[] args) {
        SpringApplication.run(BookingApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${gymflex.jwks-uri}") String uri) {
        return SecuritySupport.jwksDecoder(uri);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return SecuritySupport.statelessApi(http)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/availability").permitAll()
                        .requestMatchers("/api/bookings/**").hasRole("CUSTOMER")
                        .requestMatchers("/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        .anyRequest().denyAll())
                .build();
    }
}
