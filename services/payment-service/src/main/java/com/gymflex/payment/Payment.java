package com.gymflex.payment;

import com.gymflex.payment.domain.CommissionSplit;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {
    @Id private UUID id;
    @Column(name = "booking_id") private UUID bookingId;
    @Column(name = "customer_id") private UUID customerId;
    @Column(name = "gym_id") private UUID gymId;
    @Column(name = "owner_id") private UUID ownerId;
    private BigDecimal amount;
    private String currency;
    @Column(name = "commission_rate") private BigDecimal commissionRate;
    @Column(name = "commission_amount") private BigDecimal commissionAmount;
    @Column(name = "owner_amount") private BigDecimal ownerAmount;
    private String method;
    private String status;
    private String provider;
    @Column(name = "provider_ref") private String providerRef;
    @Column(name = "idempotency_key") private String idempotencyKey;
    @Column(name = "request_hash") private String requestHash;
    @Column(name = "created_at") private Instant createdAt;
    @Column(name = "refunded_at") private Instant refundedAt;

    protected Payment() {}

    Payment(UUID id, PaymentService.Charge c, BigDecimal rate, CommissionSplit split, String provider,
            PaymentProvider.Outcome outcome, String key, String hash) {
        this.id = id;
        this.bookingId = c.bookingId();
        this.customerId = c.customerId();
        this.gymId = c.gymId();
        this.ownerId = c.ownerId();
        this.amount = c.amount();
        this.currency = c.currency();
        this.commissionRate = rate;
        this.commissionAmount = split.commission();
        this.ownerAmount = split.ownerAmount();
        this.method = c.method();
        this.status = outcome.succeeded() ? "SUCCEEDED" : "FAILED";
        this.provider = provider;
        this.providerRef = outcome.reference();
        this.idempotencyKey = key;
        this.requestHash = hash;
        this.createdAt = Instant.now();
    }

    void refund() {
        status = "REFUNDED";
        refundedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getBookingId() { return bookingId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public BigDecimal getCommissionRate() { return commissionRate; }
    public BigDecimal getCommissionAmount() { return commissionAmount; }
    public BigDecimal getOwnerAmount() { return ownerAmount; }
    public String getMethod() { return method; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    String getRequestHash() { return requestHash; }
}
