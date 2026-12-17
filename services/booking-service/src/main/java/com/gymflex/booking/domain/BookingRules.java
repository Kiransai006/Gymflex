package com.gymflex.booking.domain;

import java.time.Duration;
import java.time.Instant;

public final class BookingRules {
    private BookingRules() {}

    public enum AfterPayment { CONFIRM, ALREADY_CONFIRMED, REFUND }

    /**
     * What to do when the payment service reports success. A booking still HELD keeps its seats until the
     * sweeper changes its status, so it is safe to confirm. A duplicate call must never trigger a refund.
     */
    public static AfterPayment afterSuccessfulPayment(BookingStatus current) {
        return switch (current) {
            case HELD -> AfterPayment.CONFIRM;
            case CONFIRMED -> AfterPayment.ALREADY_CONFIRMED;
            case CANCELLED, EXPIRED -> AfterPayment.REFUND;
        };
    }

    public static boolean canCancel(BookingStatus status, Instant start, int cutoffHours, Instant now) {
        return switch (status) {
            case HELD -> true;
            case CONFIRMED -> !now.isAfter(start.minus(Duration.ofHours(cutoffHours)));
            case CANCELLED, EXPIRED -> false;
        };
    }
}
