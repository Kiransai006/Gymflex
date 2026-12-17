package com.gymflex.payment;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Moves no money. The caller chooses the outcome so failure paths can be exercised. */
@Component
class SimulatedPaymentProvider implements PaymentProvider {
    @Override
    public String name() {
        return "SIMULATED";
    }

    @Override
    public Outcome charge(UUID paymentId, BigDecimal amount, String currency, String method, String simulate) {
        return new Outcome(!"FAILURE".equals(simulate), "sim_" + paymentId);
    }
}
