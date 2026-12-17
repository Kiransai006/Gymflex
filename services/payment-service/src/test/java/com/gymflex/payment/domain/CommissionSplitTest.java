package com.gymflex.payment.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CommissionSplitTest {
    private static CommissionSplit split(String amount, String rate) {
        return CommissionSplit.of(new BigDecimal(amount), new BigDecimal(rate));
    }

    @Test void splitsAndRoundsHalfUp() {
        assertEquals(new BigDecimal("9.90"), split("99.00", "10").commission());
        assertEquals(new BigDecimal("0.13"), split("1.25", "10").commission()); // 0.125 rounds up
    }

    @Test void partsAlwaysSumToTheAmount() {
        for (int paise = 100; paise < 3000; paise++) {
            BigDecimal amount = BigDecimal.valueOf(paise, 2);
            CommissionSplit s = CommissionSplit.of(amount, new BigDecimal("12.75"));
            assertEquals(0, amount.compareTo(s.commission().add(s.ownerAmount())));
        }
    }

    @Test void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> split("0", "10"));
        assertThrows(IllegalArgumentException.class, () -> split("10.001", "10"));
        assertThrows(IllegalArgumentException.class, () -> split("10", "51"));
        assertThrows(IllegalArgumentException.class, () -> split("10", "-1"));
    }
}
