package com.gymflex.booking;

import com.gymflex.booking.domain.BookingStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bookings")
public class Booking {
    @Id private UUID id;
    @Column(name = "customer_id") private UUID customerId;
    @Column(name = "gym_id") private UUID gymId;
    @Column(name = "owner_id") private UUID ownerId;
    @Column(name = "gym_name") private String gymName;
    @Column(name = "time_zone") private String timeZone;
    @Column(name = "start_at") private Instant startAt;
    @Column(name = "end_at") private Instant endAt;
    private int hours;
    private BigDecimal amount;
    private String currency;
    @Enumerated(EnumType.STRING) private BookingStatus status;
    @Column(name = "refund_status") private String refundStatus;
    @Column(name = "cancel_cutoff_hours") private int cancelCutoffHours;
    @Column(name = "hold_expires_at") private Instant holdExpiresAt;
    @Column(name = "payment_id") private UUID paymentId;
    @Column(name = "payment_attempted") private boolean paymentAttempted;
    @Column(name = "idempotency_key") private String idempotencyKey;
    @Column(name = "request_hash") private String requestHash;
    @Column(name = "created_at") private Instant createdAt;

    protected Booking() {}

    Booking(UUID customerId, GymClient.GymProfile gym, Instant start, int hours, Instant now, Instant holdExpiresAt,
            String idempotencyKey, String requestHash) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.gymId = gym.id();
        this.ownerId = gym.ownerId();
        this.gymName = gym.name();
        this.timeZone = gym.timeZone();
        this.startAt = start;
        this.endAt = start.plusSeconds(3600L * hours);
        this.hours = hours;
        this.amount = gym.hourlyPrice().multiply(BigDecimal.valueOf(hours));   // price snapshot
        this.currency = "INR";
        this.status = BookingStatus.HELD;
        this.refundStatus = "NONE";
        this.cancelCutoffHours = gym.cancelCutoffHours();
        this.holdExpiresAt = holdExpiresAt;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.createdAt = now;
    }

    void paymentStarted() { paymentAttempted = true; }

    void confirm(UUID payment) {
        status = BookingStatus.CONFIRMED;
        paymentId = payment;
    }

    /** Leaves HELD or CONFIRMED. If money may have moved, ask the payment service to reverse it. */
    void release(BookingStatus terminal) {
        status = terminal;
        if (paymentAttempted) refundStatus = "PENDING";
    }

    void refundRequired(UUID payment) {
        paymentId = payment;
        refundStatus = "PENDING";
    }

    void refundResult(boolean refunded) { refundStatus = refunded ? "REFUNDED" : "NONE"; }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public UUID getGymId() { return gymId; }
    public UUID getOwnerId() { return ownerId; }
    public String getGymName() { return gymName; }
    public String getTimeZone() { return timeZone; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public int getHours() { return hours; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public BookingStatus getStatus() { return status; }
    public String getRefundStatus() { return refundStatus; }
    public int getCancelCutoffHours() { return cancelCutoffHours; }
    public Instant getHoldExpiresAt() { return holdExpiresAt; }
    String getRequestHash() { return requestHash; }
}
