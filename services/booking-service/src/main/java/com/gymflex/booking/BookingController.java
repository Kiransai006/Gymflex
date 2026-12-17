package com.gymflex.booking;

import com.gymflex.booking.domain.BookingStatus;
import com.gymflex.common.SecuritySupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
class BookingController {
    private static final String KEY_PATTERN = "[A-Za-z0-9-]{8,64}";

    record HoldBody(@NotNull UUID gymId, @NotNull LocalDate date, @NotNull LocalTime startTime,
                    @Min(1) @Max(4) int hours) {}

    record PayBody(@NotBlank @Pattern(regexp = "UPI|DEBIT_CARD|CREDIT_CARD|NET_BANKING|WALLET") String method,
                   @Pattern(regexp = "SUCCESS|FAILURE") String simulate) {}

    /** Timestamps are UTC (ISO-8601); the client formats them in the gym's time zone. */
    record View(UUID id, UUID gymId, String gymName, String timeZone, Instant startAt, Instant endAt, int hours,
                BigDecimal amount, String currency, BookingStatus status, String refundStatus,
                Instant holdExpiresAt, int cancelCutoffHours) {
        static View of(Booking b) {
            return new View(b.getId(), b.getGymId(), b.getGymName(), b.getTimeZone(), b.getStartAt(), b.getEndAt(),
                    b.getHours(), b.getAmount(), b.getCurrency(), b.getStatus(), b.getRefundStatus(),
                    b.getHoldExpiresAt(), b.getCancelCutoffHours());
        }
    }

    private final BookingService service;

    BookingController(BookingService service) {
        this.service = service;
    }

    @GetMapping("/api/availability")
    List<BookingService.Slot> availability(@RequestParam UUID gymId, @RequestParam LocalDate date) {
        return service.availability(gymId, date);
    }

    @PostMapping("/api/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    View hold(@AuthenticationPrincipal Jwt jwt,
              @RequestHeader("Idempotency-Key") @Pattern(regexp = KEY_PATTERN) String key,
              @Valid @RequestBody HoldBody b) {
        return View.of(service.hold(SecuritySupport.userId(jwt), key,
                new BookingService.HoldRequest(b.gymId(), b.date(), b.startTime(), b.hours())));
    }

    @PostMapping("/api/bookings/{id}/pay")
    View pay(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
             @RequestHeader("Idempotency-Key") @Pattern(regexp = KEY_PATTERN) String key,
             @Valid @RequestBody PayBody b) {
        return View.of(service.pay(SecuritySupport.userId(jwt), id, key, b.method(), b.simulate()));
    }

    @PostMapping("/api/bookings/{id}/cancel")
    View cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return View.of(service.cancel(SecuritySupport.userId(jwt), id));
    }

    @GetMapping("/api/bookings")
    List<View> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(SecuritySupport.userId(jwt)).stream().map(View::of).toList();
    }

    @GetMapping("/api/bookings/{id}")
    View get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return View.of(service.get(SecuritySupport.userId(jwt), id));
    }
}
