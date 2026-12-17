package com.gymflex.payment;

import java.math.BigDecimal;
import java.util.UUID;

/** The seam where a Razorpay test-mode adapter plugs in (Phase 2). No card data ever passes through here. */
public interface PaymentProvider {
    record Outcome(boolean succeeded, String reference) {}

    String name();

    Outcome charge(UUID paymentId, BigDecimal amount, String currency, String method, String simulate);
}
