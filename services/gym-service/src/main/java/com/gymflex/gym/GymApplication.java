package com.gymflex.gym;

import com.gymflex.common.SecuritySupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@SpringBootApplication(scanBasePackages = "com.gymflex")
public class GymApplication {
    public static void main(String[] args) {
        SpringApplication.run(GymApplication.class, args);
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${gymflex.jwks-uri}") String uri) {
        return SecuritySupport.jwksDecoder(uri);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return SecuritySupport.statelessApi(http)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/internal/**").permitAll()          // guarded by InternalTokenFilter
                        .requestMatchers(HttpMethod.GET, "/api/gyms/**", "/api/locations/**", "/api/facilities").permitAll()
                        .requestMatchers("/api/owner/**").hasRole("OWNER")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        .anyRequest().denyAll())
                .build();
    }
}
