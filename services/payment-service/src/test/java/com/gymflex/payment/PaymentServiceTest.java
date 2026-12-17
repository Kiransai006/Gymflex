package com.gymflex.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gymflex.common.ApiException;
import com.gymflex.common.Hashing;
import com.gymflex.payment.domain.CommissionSplit;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock PaymentRepository payments;
    @Mock CommissionRepository commissions;
    @Mock PaymentProvider provider;

    private PaymentService service;

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, commissions, provider, new NoOpTransactionManager(),
                new SimpleMeterRegistry());
    }

    @Test
    void chargesOnceUsingConfiguredCommission() {
        PaymentService.Charge charge = charge();
        when(payments.findByIdempotencyKey("charge-key")).thenReturn(Optional.empty());
        when(payments.findCharge(charge.bookingId())).thenReturn(Optional.empty());
        when(commissions.findTopByOrderByIdDesc())
                .thenReturn(Optional.of(new CommissionSetting(new BigDecimal("10"), UUID.randomUUID())));
        when(provider.name()).thenReturn("SIMULATED");
        when(provider.charge(any(), any(), any(), any(), any())).thenReturn(new PaymentProvider.Outcome(true, "ref"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentService.Result result = service.charge("charge-key", charge);

        assertEquals("SUCCEEDED", result.status());
        verify(provider).charge(any(), any(), any(), any(), any());
        verify(payments).saveAndFlush(any(Payment.class));
    }

    @Test
    void replaysTheSameIdempotentRequestWithoutCallingProvider() {
        PaymentService.Charge charge = charge();
        Payment existing = payment(charge, "charge-key");
        when(payments.findByIdempotencyKey("charge-key")).thenReturn(Optional.of(existing));

        PaymentService.Result result = service.charge("charge-key", charge);

        assertEquals(existing.getId(), result.paymentId());
        assertEquals("SUCCEEDED", result.status());
        verify(provider, never()).charge(any(), any(), any(), any(), any());
    }

    @Test
    void rejectsReuseOfIdempotencyKeyForDifferentRequest() {
        PaymentService.Charge original = charge();
        Payment existing = payment(original, "charge-key");
        PaymentService.Charge changed = new PaymentService.Charge(original.bookingId(), original.customerId(),
                original.gymId(), original.ownerId(), new BigDecimal("21.00"), original.currency(),
                original.method(), original.simulate());
        when(payments.findByIdempotencyKey("charge-key")).thenReturn(Optional.of(existing));

        ApiException error = assertThrows(ApiException.class, () -> service.charge("charge-key", changed));

        assertEquals("IDEMPOTENCY_KEY_REUSED", error.code());
    }

    @Test
    void refundChangesSuccessfulChargeToRefundedAndCanBeRepeated() {
        Payment existing = payment(charge(), "charge-key");
        when(payments.lockCharge(existing.getBookingId())).thenReturn(Optional.of(existing));

        assertTrue(service.refund(existing.getBookingId()));
        assertEquals("REFUNDED", existing.getStatus());
        assertTrue(service.refund(existing.getBookingId()));
        assertEquals("REFUNDED", existing.getStatus());
    }

    @Test
    void refundReturnsFalseWhenBookingHasNoCharge() {
        UUID booking = UUID.randomUUID();
        when(payments.lockCharge(booking)).thenReturn(Optional.empty());

        assertFalse(service.refund(booking));
    }

    @Test
    void validatesCommissionRateBeforeSaving() {
        assertEquals("INVALID_RATE", assertThrows(ApiException.class,
                () -> service.setRate(UUID.randomUUID(), new BigDecimal("50.01"))).code());

        when(commissions.save(any(CommissionSetting.class))).thenAnswer(invocation -> invocation.getArgument(0));
        CommissionSetting setting = service.setRate(UUID.randomUUID(), new BigDecimal("12.5"));

        assertEquals(new BigDecimal("12.5"), setting.getRatePercent());
    }

    @Test
    void returnsRecentPaymentsFromRepository() {
        List<Payment> recent = List.of(payment(charge(), "charge-key"));
        when(payments.findTop100ByOrderByCreatedAtDesc()).thenReturn(recent);

        assertEquals(recent, service.recent());
    }

    private static PaymentService.Charge charge() {
        return new PaymentService.Charge(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("20.00"), "INR", "UPI", null);
    }

    private static Payment payment(PaymentService.Charge charge, String key) {
        return new Payment(UUID.randomUUID(), charge, new BigDecimal("10"),
                CommissionSplit.of(charge.amount(), new BigDecimal("10")), "SIMULATED",
                new PaymentProvider.Outcome(true, "reference"), key, requestHash(charge));
    }

    private static String requestHash(PaymentService.Charge charge) {
        return Hashing.sha256(charge.bookingId() + "|" + charge.customerId() + "|"
                + charge.amount().stripTrailingZeros().toPlainString() + "|" + charge.currency() + "|" + charge.method());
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
