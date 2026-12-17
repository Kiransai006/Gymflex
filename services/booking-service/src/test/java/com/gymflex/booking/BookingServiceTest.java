package com.gymflex.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

import com.gymflex.booking.domain.BookingStatus;
import com.gymflex.common.ApiException;
import com.gymflex.common.Hashing;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
    private static final Instant NOW = Instant.parse("2030-01-01T00:30:00Z");
    private static final UUID GYM_ID = UUID.randomUUID();

    @Mock BookingRepository bookings;
    @Mock SlotInventoryRepository slots;
    @Mock GymClient gyms;
    @Mock PaymentClient payments;

    private BookingService service;

    @BeforeEach
    void setUp() {
        service = new BookingService(bookings, slots, gyms, payments, new NoOpTransactionManager(),
                new SimpleMeterRegistry(), Clock.fixed(NOW, ZoneOffset.UTC), java.time.Duration.ofMinutes(10), 3, 30);
    }

    @Test
    void availabilityReturnsOnlyFutureHoursAndAccountsForReservations() {
        LocalDate date = LocalDate.of(2030, 1, 1);
        Instant sevenAmIst = date.atTime(7, 0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        when(gyms.bookableGym(GYM_ID)).thenReturn(profile(Set.of()));
        when(slots.reserved(GYM_ID, date.atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant(),
                date.plusDays(1).atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant()))
                .thenReturn(Map.of(sevenAmIst, 2));

        List<BookingService.Slot> availability = service.availability(GYM_ID, date);

        assertEquals(List.of(LocalTime.of(7, 0), LocalTime.of(8, 0)),
                availability.stream().map(BookingService.Slot::startTime).toList());
        assertEquals(1, availability.get(0).remaining());
        assertEquals(3, availability.get(1).remaining());
    }

    @Test
    void availabilityIsEmptyOnGymClosure() {
        LocalDate date = LocalDate.of(2030, 1, 1);
        when(gyms.bookableGym(GYM_ID)).thenReturn(profile(Set.of(date)));

        assertEquals(List.of(), service.availability(GYM_ID, date));
        verify(slots, org.mockito.Mockito.never()).reserved(GYM_ID, date.atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant(),
                date.plusDays(1).atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant());
    }

    @Test
    void idempotentHoldReplaysTheOriginalBooking() {
        UUID customer = UUID.randomUUID();
        String key = "hold-key";
        BookingService.HoldRequest request = new BookingService.HoldRequest(GYM_ID,
                LocalDate.of(2030, 1, 2), LocalTime.of(10, 0), 1);
        String hash = requestHash(request);
        Booking existing = new Booking(customer, profile(Set.of()), NOW.plusSeconds(86400), 1, NOW,
                NOW.plusSeconds(600), key, hash);
        when(bookings.findByCustomerIdAndIdempotencyKey(customer, key)).thenReturn(Optional.of(existing));

        Booking result = service.hold(customer, key, request);

        assertEquals(existing.getId(), result.getId());
    }

    @Test
    void idempotencyKeyCannotBeReusedForDifferentHold() {
        UUID customer = UUID.randomUUID();
        String key = "hold-key";
        BookingService.HoldRequest original = new BookingService.HoldRequest(GYM_ID,
                LocalDate.of(2030, 1, 2), LocalTime.of(10, 0), 1);
        Booking existing = new Booking(customer, profile(Set.of()), NOW.plusSeconds(86400), 1, NOW,
                NOW.plusSeconds(600), key, requestHash(original));
        when(bookings.findByCustomerIdAndIdempotencyKey(customer, key)).thenReturn(Optional.of(existing));
        BookingService.HoldRequest changed = new BookingService.HoldRequest(GYM_ID,
                original.date(), original.startTime(), 2);

        ApiException error = assertThrows(ApiException.class, () -> service.hold(customer, key, changed));

        assertEquals("IDEMPOTENCY_KEY_REUSED", error.code());
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.status());
    }

    @Test
    void rejectsNewHoldWhenCustomerAlreadyHasMaximumActiveHolds() {
        UUID customer = UUID.randomUUID();
        BookingService.HoldRequest request = new BookingService.HoldRequest(GYM_ID,
                LocalDate.of(2030, 1, 2), LocalTime.of(7, 0), 1);
        when(bookings.findByCustomerIdAndIdempotencyKey(customer, "new-key")).thenReturn(Optional.empty());
        when(gyms.bookableGym(GYM_ID)).thenReturn(profile(Set.of()));
        when(bookings.countByCustomerIdAndStatus(customer, BookingStatus.HELD)).thenReturn(3L);

        ApiException error = assertThrows(ApiException.class, () -> service.hold(customer, "new-key", request));

        assertEquals("TOO_MANY_HOLDS", error.code());
        assertEquals(HttpStatus.CONFLICT, error.status());
    }

    @Test
    void bookingLookupIsScopedToTheCustomer() {
        UUID customer = UUID.randomUUID();
        UUID booking = UUID.randomUUID();
        when(bookings.findByIdAndCustomerId(booking, customer)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> service.get(customer, booking));

        assertEquals(HttpStatus.NOT_FOUND, error.status());
    }

    @Test
    void mineReturnsTheCustomersRecentBookings() {
        UUID customer = UUID.randomUUID();
        List<Booking> result = List.of();
        when(bookings.findTop100ByCustomerIdOrderByStartAtDesc(customer)).thenReturn(result);

        assertEquals(result, service.mine(customer));
    }

    @Test
    void successfulPaymentConfirmsTheHeldBooking() {
        UUID customer = UUID.randomUUID();
        Booking booking = heldBooking(customer);
        UUID paymentId = UUID.randomUUID();
        when(bookings.lockById(booking.getId())).thenReturn(Optional.of(booking), Optional.of(booking));
        when(payments.charge(anyString(), any(PaymentClient.Charge.class)))
                .thenReturn(new PaymentClient.Result(paymentId, "SUCCEEDED"));

        Booking result = service.pay(customer, booking.getId(), "pay-key", "UPI", null);

        assertEquals(BookingStatus.CONFIRMED, result.getStatus());
        assertEquals(booking.getId(), result.getId());
        verify(payments).charge(anyString(), any(PaymentClient.Charge.class));
    }

    @Test
    void failedPaymentLeavesHoldAndReturnsPaymentRequired() {
        UUID customer = UUID.randomUUID();
        Booking booking = heldBooking(customer);
        when(bookings.lockById(booking.getId())).thenReturn(Optional.of(booking));
        when(payments.charge(anyString(), any(PaymentClient.Charge.class)))
                .thenReturn(new PaymentClient.Result(UUID.randomUUID(), "FAILED"));

        ApiException error = assertThrows(ApiException.class,
                () -> service.pay(customer, booking.getId(), "pay-key", "UPI", null));

        assertEquals(HttpStatus.PAYMENT_REQUIRED, error.status());
        verify(payments).charge(anyString(), any(PaymentClient.Charge.class));
    }

    @Test
    void cancellationReleasesSlotAndReturnsUpdatedBooking() {
        UUID customer = UUID.randomUUID();
        Booking booking = heldBooking(customer);
        when(bookings.lockById(booking.getId())).thenReturn(Optional.of(booking));
        when(bookings.findById(booking.getId())).thenReturn(Optional.empty());
        when(bookings.findByIdAndCustomerId(booking.getId(), customer)).thenReturn(Optional.of(booking));

        Booking result = service.cancel(customer, booking.getId());

        assertEquals(BookingStatus.CANCELLED, result.getStatus());
        verify(slots).release(booking.getGymId(), booking.getStartAt(), booking.getHours());
    }

    private static GymClient.GymProfile profile(Set<LocalDate> closures) {
        return new GymClient.GymProfile(GYM_ID, UUID.randomUUID(), "Gym", true, new BigDecimal("100.00"), 3,
                LocalTime.of(5, 0), LocalTime.of(9, 0), "Asia/Kolkata", 2, closures);
    }

    private static String requestHash(BookingService.HoldRequest request) {
        return Hashing.sha256(request.gymId() + "|" + request.date() + "|" + request.startTime() + "|" + request.hours());
    }

    private static Booking heldBooking(UUID customer) {
        return new Booking(customer, profile(Set.of()), NOW.plusSeconds(86400), 1, NOW,
                NOW.plusSeconds(600), "existing-key", "request-hash");
    }

    private static final class NoOpTransactionManager extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {}

        @Override
        protected void doCommit(DefaultTransactionStatus status) {}

        @Override
        protected void doRollback(DefaultTransactionStatus status) {}
    }
}
