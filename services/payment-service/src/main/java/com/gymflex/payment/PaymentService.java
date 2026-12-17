package com.gymflex.payment;

import com.gymflex.common.ApiException;
import com.gymflex.common.Hashing;
import com.gymflex.payment.domain.CommissionSplit;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentService {

    public record Charge(UUID bookingId, UUID customerId, UUID gymId, UUID ownerId, BigDecimal amount,
                         String currency, String method, String simulate) {}
    public record Result(UUID paymentId, String status) {}

    private final PaymentRepository payments;
    private final CommissionRepository commissions;
    private final PaymentProvider provider;
    private final TransactionTemplate tx;
    private final MeterRegistry metrics;

    PaymentService(PaymentRepository payments, CommissionRepository commissions, PaymentProvider provider,
                   PlatformTransactionManager txManager, MeterRegistry metrics) {
        this.payments = payments;
        this.commissions = commissions;
        this.provider = provider;
        this.tx = new TransactionTemplate(txManager);
        this.metrics = metrics;
    }

    /**
     * Idempotent twice over: by key, and by booking (one successful charge per booking, enforced by a
     * unique index). A real provider must be called outside the transaction with its own idempotency key.
     */
    public Result charge(String key, Charge c) {
        String hash = Hashing.sha256(c.bookingId() + "|" + c.customerId() + "|"
                + c.amount().stripTrailingZeros().toPlainString() + "|" + c.currency() + "|" + c.method());
        var byKey = payments.findByIdempotencyKey(key);
        if (byKey.isPresent()) return replay(byKey.get(), hash);
        var charged = payments.findCharge(c.bookingId());
        if (charged.isPresent()) return result(charged.get());
        try {
            Payment saved = tx.execute(s -> {
                BigDecimal rate = rate();
                UUID id = UUID.randomUUID();
                var split = CommissionSplit.of(c.amount(), rate);
                var outcome = provider.charge(id, c.amount(), c.currency(), c.method(), c.simulate());
                return payments.saveAndFlush(new Payment(id, c, rate, split, provider.name(), outcome, key, hash));
            });
            metrics.counter("gymflex.payments", "status", saved.getStatus()).increment();
            return result(saved);
        } catch (DataIntegrityViolationException e) {
            return payments.findByIdempotencyKey(key).map(p -> replay(p, hash))
                    .or(() -> payments.findCharge(c.bookingId()).map(PaymentService::result))
                    .orElseThrow(() -> e);
        }
    }

    /** Full refund of a booking's charge, if there is one. Safe to call repeatedly. */
    public boolean refund(UUID bookingId) {
        return Boolean.TRUE.equals(tx.execute(s -> payments.lockCharge(bookingId).map(p -> {
            if ("SUCCEEDED".equals(p.getStatus())) {
                p.refund();
                metrics.counter("gymflex.payments", "status", "REFUNDED").increment();
            }
            return true;
        }).orElse(false)));
    }

    public BigDecimal rate() {
        return commissions.findTopByOrderByIdDesc().orElseThrow().getRatePercent();
    }

    public CommissionSetting setRate(UUID admin, BigDecimal rate) {
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.valueOf(50)) > 0) {
            throw ApiException.badRequest("INVALID_RATE", "Commission must be between 0 and 50 percent");
        }
        return commissions.save(new CommissionSetting(rate, admin));
    }

    public List<Payment> recent() {
        return payments.findTop100ByOrderByCreatedAtDesc();
    }

    private static Result replay(Payment p, String hash) {
        if (!p.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "IDEMPOTENCY_KEY_REUSED",
                    "This idempotency key was used for a different payment");
        }
        return result(p);
    }

    private static Result result(Payment p) {
        // A refunded charge must never look like a fresh success.
        return new Result(p.getId(), p.getStatus());
    }
}
