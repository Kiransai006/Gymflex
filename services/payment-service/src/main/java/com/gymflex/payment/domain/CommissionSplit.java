package com.gymflex.payment.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money is BigDecimal at two decimals. The owner gets the remainder, so the parts always add up. */
public record CommissionSplit(BigDecimal commission, BigDecimal ownerAmount) {

    public static CommissionSplit of(BigDecimal amount, BigDecimal ratePercent) {
        if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount must be positive with at most two decimals");
        }
        if (ratePercent.signum() < 0 || ratePercent.compareTo(BigDecimal.valueOf(50)) > 0) {
            throw new IllegalArgumentException("Commission rate must be between 0 and 50");
        }
        BigDecimal commission = amount.multiply(ratePercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new CommissionSplit(commission, amount.setScale(2, RoundingMode.UNNECESSARY).subtract(commission));
    }
}
