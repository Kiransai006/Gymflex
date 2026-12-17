package com.gymflex.booking.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BookingDomainTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private final Instant now = Instant.parse("2030-01-01T00:00:00Z"); // 05:30 IST
    private final SlotPlan.Hours gym = new SlotPlan.Hours(LocalTime.of(5, 0), LocalTime.of(23, 0), IST,
            Set.of(LocalDate.of(2030, 1, 5)));

    private List<Instant> plan(String date, int hour, int hours) {
        return SlotPlan.plan(LocalDate.parse(date), LocalTime.of(hour, 0), hours, gym, now, 30);
    }

    private String rejection(String date, int hour, int hours) {
        return assertThrows(SlotPlan.Rejected.class, () -> plan(date, hour, hours)).code();
    }

    @Test void convertsIndianLocalHoursToUtc() {
        assertEquals(List.of(Instant.parse("2030-01-01T00:30:00Z"), Instant.parse("2030-01-01T01:30:00Z")),
                plan("2030-01-01", 6, 2));
    }

    @Test void enforcesOpeningHoursIncludingMidnightWrap() {
        assertEquals("OUTSIDE_OPENING_HOURS", rejection("2030-01-02", 4, 1));
        assertEquals("OUTSIDE_OPENING_HOURS", rejection("2030-01-02", 22, 2));
        assertEquals("OUTSIDE_OPENING_HOURS", rejection("2030-01-02", 23, 4));
        assertEquals(1, plan("2030-01-02", 22, 1).size());
    }

    @Test void rejectsPastClosedFarFutureAndBadDurations() {
        assertEquals("IN_THE_PAST", rejection("2030-01-01", 5, 1));
        assertEquals("GYM_CLOSED", rejection("2030-01-05", 10, 1));
        assertEquals("TOO_FAR_AHEAD", rejection("2030-02-05", 10, 1));
        assertEquals("INVALID_DURATION", rejection("2030-01-02", 10, 5));
        assertEquals("INVALID_DURATION", rejection("2030-01-02", 10, 0));
    }

    @Test void duplicatePaymentConfirmationNeverRefunds() {
        assertEquals(BookingRules.AfterPayment.ALREADY_CONFIRMED,
                BookingRules.afterSuccessfulPayment(BookingStatus.CONFIRMED));
        assertEquals(BookingRules.AfterPayment.CONFIRM, BookingRules.afterSuccessfulPayment(BookingStatus.HELD));
        assertEquals(BookingRules.AfterPayment.REFUND, BookingRules.afterSuccessfulPayment(BookingStatus.EXPIRED));
        assertEquals(BookingRules.AfterPayment.REFUND, BookingRules.afterSuccessfulPayment(BookingStatus.CANCELLED));
    }

    @Test void cancellationRespectsCutoff() {
        Instant start = now.plus(Duration.ofHours(5));
        assertTrue(BookingRules.canCancel(BookingStatus.CONFIRMED, start, 5, now));
        assertFalse(BookingRules.canCancel(BookingStatus.CONFIRMED, start, 6, now));
        assertTrue(BookingRules.canCancel(BookingStatus.HELD, start, 6, now));
        assertFalse(BookingRules.canCancel(BookingStatus.CANCELLED, start, 0, now));
    }
}
