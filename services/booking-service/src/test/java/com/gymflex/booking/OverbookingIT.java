package com.gymflex.booking;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import com.gymflex.common.ApiException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest(properties = {"DB_PASSWORD=unused", "INTERNAL_TOKEN=test-only-internal-token-000000", "management.server.port=0"})
class OverbookingIT {
    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @MockitoBean GymClient gyms;
    @Autowired BookingService service;

    @Test
    void fiftyCustomersCompeteForThreePlaces() throws Exception {
        UUID gymId = UUID.randomUUID();
        when(gyms.bookableGym(gymId)).thenReturn(new GymClient.GymProfile(gymId, UUID.randomUUID(), "Demo", true,
                new BigDecimal("99.00"), 3, LocalTime.of(5, 0), LocalTime.of(23, 0), "Asia/Kolkata", 2, Set.of()));
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(2);
        var request = new BookingService.HoldRequest(gymId, date, LocalTime.of(10, 0), 2);

        int won = 0;
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = new ArrayList<Future<Boolean>>();
            for (int i = 0; i < 50; i++) {
                futures.add(pool.submit(() -> {
                    try {
                        service.hold(UUID.randomUUID(), UUID.randomUUID().toString(), request);
                        return true;
                    } catch (ApiException e) {
                        assertEquals("SLOT_FULL", e.code());
                        return false;
                    }
                }));
            }
            for (var f : futures) if (f.get()) won++;
        }
        assertEquals(3, won);
        assertTrue(service.availability(gymId, date).stream()
                .filter(s -> s.startTime().getHour() == 10 || s.startTime().getHour() == 11)
                .allMatch(s -> s.remaining() == 0));
    }

    @Test
    void sameIdempotencyKeyReturnsSameBooking() {
        UUID gymId = UUID.randomUUID();
        when(gyms.bookableGym(gymId)).thenReturn(new GymClient.GymProfile(gymId, UUID.randomUUID(), "Demo", true,
                new BigDecimal("99.00"), 3, LocalTime.of(5, 0), LocalTime.of(23, 0), "Asia/Kolkata", 2, Set.of()));
        var request = new BookingService.HoldRequest(gymId,
                LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(3), LocalTime.of(7, 0), 1);
        UUID customer = UUID.randomUUID();
        assertEquals(service.hold(customer, "same-key-123", request).getId(),
                service.hold(customer, "same-key-123", request).getId());
    }
}
