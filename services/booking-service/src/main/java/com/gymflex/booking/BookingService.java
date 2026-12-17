package com.gymflex.booking;

import com.gymflex.booking.domain.BookingRules;
import com.gymflex.booking.domain.BookingStatus;
import com.gymflex.booking.domain.SlotPlan;
import com.gymflex.common.ApiException;
import com.gymflex.common.Hashing;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transactions are explicit here so that no database transaction (and no row lock) is ever held
 * open across a network call.
 */
@Service
public class BookingService {
    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    public record HoldRequest(UUID gymId, LocalDate date, LocalTime startTime, int hours) {}
    public record Slot(LocalTime startTime, Instant startAt, int capacity, int remaining) {}

    private final BookingRepository bookings;
    private final SlotInventoryRepository slots;
    private final GymClient gyms;
    private final PaymentClient payments;
    private final TransactionTemplate tx;
    private final MeterRegistry metrics;
    private final Clock clock;
    private final Duration holdTtl;
    private final int maxActiveHolds;
    private final int maxAdvanceDays;

    BookingService(BookingRepository bookings, SlotInventoryRepository slots, GymClient gyms, PaymentClient payments,
                   PlatformTransactionManager txManager, MeterRegistry metrics, Clock clock,
                   @Value("${gymflex.booking.hold-ttl}") Duration holdTtl,
                   @Value("${gymflex.booking.max-active-holds}") int maxActiveHolds,
                   @Value("${gymflex.booking.max-advance-days}") int maxAdvanceDays) {
        this.bookings = bookings;
        this.slots = slots;
        this.gyms = gyms;
        this.payments = payments;
        this.tx = new TransactionTemplate(txManager);
        this.metrics = metrics;
        this.clock = clock;
        this.holdTtl = holdTtl;
        this.maxActiveHolds = maxActiveHolds;
        this.maxAdvanceDays = maxAdvanceDays;
    }

    public List<Slot> availability(UUID gymId, LocalDate date) {
        var gym = gyms.bookableGym(gymId);
        if (gym.closures().contains(date)) return List.of();
        ZoneId zone = ZoneId.of(gym.timeZone());
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Map<Instant, Integer> taken = slots.reserved(gymId, dayStart, date.plusDays(1).atStartOfDay(zone).toInstant());
        Instant now = clock.instant();
        boolean inWindow = !date.isAfter(LocalDate.now(clock.withZone(zone)).plusDays(maxAdvanceDays));
        List<Slot> result = new ArrayList<>();
        for (int h = gym.openTime().getHour(); inWindow && h < gym.closeTime().getHour(); h++) {
            Instant start = ZonedDateTime.of(date, LocalTime.of(h, 0), zone).toInstant();
            if (start.isAfter(now)) {
                result.add(new Slot(LocalTime.of(h, 0), start, gym.capacity(),
                        Math.max(0, gym.capacity() - taken.getOrDefault(start, 0))));
            }
        }
        return result;
    }

    public Booking hold(UUID customer, String key, HoldRequest r) {
        String hash = Hashing.sha256(r.gymId() + "|" + r.date() + "|" + r.startTime() + "|" + r.hours());
        var existing = bookings.findByCustomerIdAndIdempotencyKey(customer, key);
        if (existing.isPresent()) return replay(existing.get(), hash);

        var gym = gyms.bookableGym(r.gymId());
        Instant now = clock.instant();
        List<Instant> plan;
        try {
            plan = SlotPlan.plan(r.date(), r.startTime(), r.hours(), new SlotPlan.Hours(gym.openTime(),
                    gym.closeTime(), ZoneId.of(gym.timeZone()), gym.closures()), now, maxAdvanceDays);
        } catch (SlotPlan.Rejected e) {
            throw ApiException.badRequest(e.code(), e.getMessage());
        }
        if (bookings.countByCustomerIdAndStatus(customer, BookingStatus.HELD) >= maxActiveHolds) {
            throw ApiException.conflict("TOO_MANY_HOLDS", "Pay for or cancel your pending bookings first");
        }
        try {
            Booking created = metrics.timer("gymflex.booking.hold").record(() -> tx.execute(status -> {
                Booking b = bookings.saveAndFlush(new Booking(customer, gym, plan.getFirst(), r.hours(), now,
                        now.plus(holdTtl), key, hash));
                for (Instant slot : plan) {   // always ascending, so two bookings cannot deadlock
                    if (!slots.reserve(gym.id(), slot, gym.capacity())) {
                        throw ApiException.conflict("SLOT_FULL", "One of the selected hours is fully booked");
                    }
                }
                return b;
            }));
            count("held");
            return created;
        } catch (ApiException e) {
            count("rejected");
            throw e;
        } catch (DataIntegrityViolationException e) {
            // Either a concurrent request with the same key won, or the customer already has this time.
            return bookings.findByCustomerIdAndIdempotencyKey(customer, key)
                    .map(b -> replay(b, hash))
                    .orElseThrow(() -> ApiException.conflict("OVERLAPPING_BOOKING",
                            "You already have a booking at this time"));
        }
    }

    public Booking pay(UUID customer, UUID id, String key, String method, String simulate) {
        Booking current = tx.execute(s -> {
            Booking b = lockOwned(customer, id);
            if (b.getStatus() == BookingStatus.CONFIRMED) return b;
            if (b.getStatus() != BookingStatus.HELD || !clock.instant().isBefore(b.getHoldExpiresAt())) {
                throw ApiException.conflict("HOLD_EXPIRED", "This hold is no longer payable. Book the slot again.");
            }
            b.paymentStarted();   // committed BEFORE the charge, so a crash still leads to reconciliation
            return b;
        });
        if (current.getStatus() == BookingStatus.CONFIRMED) return current;

        var result = payments.charge(id + ":" + key, new PaymentClient.Charge(id, customer, current.getGymId(),
                current.getOwnerId(), current.getAmount(), current.getCurrency(), method, simulate));
        if (!"SUCCEEDED".equals(result.status())) {
            count("payment_failed");
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED",
                    "Payment failed. Your slot stays held until the timer ends.");
        }
        Booking settled = tx.execute(s -> {
            Booking b = lockOwned(customer, id);
            switch (BookingRules.afterSuccessfulPayment(b.getStatus())) {
                case CONFIRM -> b.confirm(result.paymentId());
                case REFUND -> b.refundRequired(result.paymentId());
                case ALREADY_CONFIRMED -> { }
            }
            return b;
        });
        if (settled.getStatus() != BookingStatus.CONFIRMED) {
            attemptRefund(id);
            throw ApiException.conflict("HOLD_EXPIRED", "The hold ended during payment. The amount is being refunded.");
        }
        count("confirmed");
        return settled;
    }

    public Booking cancel(UUID customer, UUID id) {
        tx.executeWithoutResult(s -> {
            Booking b = lockOwned(customer, id);
            if (b.getStatus() == BookingStatus.CANCELLED) return;   // idempotent
            if (!BookingRules.canCancel(b.getStatus(), b.getStartAt(), b.getCancelCutoffHours(), clock.instant())) {
                throw ApiException.conflict("NOT_CANCELLABLE", "The cancellation window has closed");
            }
            b.release(BookingStatus.CANCELLED);
            slots.release(b.getGymId(), b.getStartAt(), b.getHours());
            count("cancelled");
        });
        attemptRefund(id);
        return get(customer, id);
    }

    public Booking get(UUID customer, UUID id) {
        // Looking up by id AND owner prevents insecure direct object references.
        return bookings.findByIdAndCustomerId(id, customer).orElseThrow(() -> ApiException.notFound("Booking"));
    }

    public List<Booking> mine(UUID customer) {
        return bookings.findTop100ByCustomerIdOrderByStartAtDesc(customer);
    }

    @Scheduled(fixedDelayString = "${gymflex.booking.sweep-interval}")
    public void sweep() {
        tx.executeWithoutResult(s -> bookings.lockExpiredHolds(clock.instant()).forEach(b -> {
            b.release(BookingStatus.EXPIRED);
            slots.release(b.getGymId(), b.getStartAt(), b.getHours());
            count("expired");
        }));
        bookings.findTop50ByRefundStatus("PENDING").forEach(b -> attemptRefund(b.getId()));
    }

    private void attemptRefund(UUID id) {
        Booking b = bookings.findById(id).orElse(null);
        if (b == null || !"PENDING".equals(b.getRefundStatus())) return;
        try {
            boolean refunded = payments.refund(id);
            tx.executeWithoutResult(s -> bookings.lockById(id).ifPresent(x -> x.refundResult(refunded)));
        } catch (RuntimeException e) {
            log.warn("Refund for booking {} still pending: {}", id, e.getClass().getSimpleName());
        }
    }

    private Booking lockOwned(UUID customer, UUID id) {
        return bookings.lockById(id).filter(b -> b.getCustomerId().equals(customer))
                .orElseThrow(() -> ApiException.notFound("Booking"));
    }

    private static Booking replay(Booking b, String hash) {
        if (!b.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "IDEMPOTENCY_KEY_REUSED",
                    "This idempotency key was used for a different request");
        }
        return b;
    }

    private void count(String outcome) {
        metrics.counter("gymflex.bookings", "outcome", outcome).increment();
    }
}
