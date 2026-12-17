package com.gymflex.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SimulatedPaymentProviderTest {
    private final SimulatedPaymentProvider provider = new SimulatedPaymentProvider();

    @Test
    void reportsSuccessfulChargeByDefault() {
        UUID paymentId = UUID.randomUUID();

        PaymentProvider.Outcome outcome = provider.charge(paymentId, new BigDecimal("20.00"), "INR", "UPI", null);

        assertTrue(outcome.succeeded());
        assertEquals("sim_" + paymentId, outcome.reference());
        assertEquals("SIMULATED", provider.name());
    }

    @Test
    void reportsFailureOnlyWhenExplicitlyRequested() {
        PaymentProvider.Outcome outcome = provider.charge(UUID.randomUUID(), BigDecimal.TEN, "INR", "UPI", "FAILURE");

        assertFalse(outcome.succeeded());
    }
}
