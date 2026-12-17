package com.gymflex.booking;

import com.gymflex.common.ApiException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class GymClient {
    private static final Logger log = LoggerFactory.getLogger(GymClient.class);

    public record GymProfile(UUID id, UUID ownerId, String name, boolean bookable, BigDecimal hourlyPrice,
                             int capacity, LocalTime openTime, LocalTime closeTime, String timeZone,
                             int cancelCutoffHours, Set<LocalDate> closures) {}

    private final RestClient http;

    GymClient(RestClient.Builder builder, @Value("${gymflex.gym-service-url}") String url,
              @Value("${gymflex.internal-token}") String token) {
        this.http = HttpClients.internal(builder.clone(), url, token);
    }

    public GymProfile bookableGym(UUID id) {
        GymProfile gym;
        try {
            gym = http.get().uri("/internal/gyms/{id}/booking-profile", id).retrieve().body(GymProfile.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw ApiException.notFound("Gym");
        } catch (RestClientException e) {
            log.error("gym-service call failed: {}", e.getClass().getSimpleName());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GYM_SERVICE_UNAVAILABLE", "Please try again shortly");
        }
        if (gym == null || !gym.bookable()) {
            throw ApiException.conflict("GYM_NOT_BOOKABLE", "This gym is not accepting bookings");
        }
        return gym;
    }
}
