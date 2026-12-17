package com.gymflex.booking.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Turns "this date, from this hour, for N hours" into UTC slot start times, enforcing the gym's rules. */
public final class SlotPlan {
    public static final int MAX_HOURS = 4;

    private SlotPlan() {}

    public static final class Rejected extends RuntimeException {
        private final String code;
        Rejected(String code, String message) { super(message); this.code = code; }
        public String code() { return code; }
    }

    public record Hours(LocalTime open, LocalTime close, ZoneId zone, Set<LocalDate> closures) {}

    public static List<Instant> plan(LocalDate date, LocalTime start, int hours, Hours gym,
                                     Instant now, int maxAdvanceDays) {
        if (hours < 1 || hours > MAX_HOURS) throw new Rejected("INVALID_DURATION", "Book between 1 and 4 hours");
        if (start.getMinute() != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            throw new Rejected("INVALID_START", "Slots start on the hour");
        }
        if (gym.closures().contains(date)) throw new Rejected("GYM_CLOSED", "The gym is closed on this date");
        int endHour = start.getHour() + hours;   // integer arithmetic: LocalTime would wrap past midnight
        if (start.isBefore(gym.open()) || endHour > gym.close().getHour()) {
            throw new Rejected("OUTSIDE_OPENING_HOURS", "The booking falls outside opening hours");
        }
        LocalDate today = ZonedDateTime.ofInstant(now, gym.zone()).toLocalDate();
        if (date.isAfter(today.plusDays(maxAdvanceDays))) {
            throw new Rejected("TOO_FAR_AHEAD", "Bookings open " + maxAdvanceDays + " days in advance");
        }
        Instant first = ZonedDateTime.of(date, start, gym.zone()).toInstant();
        if (!first.isAfter(now)) throw new Rejected("IN_THE_PAST", "This slot has already started");
        List<Instant> slots = new ArrayList<>(hours);
        for (int i = 0; i < hours; i++) slots.add(first.plusSeconds(3600L * i));
        return List.copyOf(slots);
    }
}
