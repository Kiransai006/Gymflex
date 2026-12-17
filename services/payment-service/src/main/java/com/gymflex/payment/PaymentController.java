package com.gymflex.payment;

import com.gymflex.common.SecuritySupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
class PaymentController {

    record ChargeBody(@NotNull UUID bookingId, @NotNull UUID customerId, @NotNull UUID gymId, @NotNull UUID ownerId,
                      @NotNull @DecimalMin("1.00") @Digits(integer = 10, fraction = 2) BigDecimal amount,
                      @NotBlank @Pattern(regexp = "INR") String currency,
                      @NotBlank @Pattern(regexp = "UPI|DEBIT_CARD|CREDIT_CARD|NET_BANKING|WALLET") String method,
                      @Pattern(regexp = "SUCCESS|FAILURE") String simulate) {}

    record RefundBody(@NotNull UUID bookingId) {}
    record RateBody(@NotNull @Digits(integer = 2, fraction = 2) BigDecimal ratePercent) {}

    private final PaymentService service;

    PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping("/internal/payments")
    PaymentService.Result charge(@RequestHeader("Idempotency-Key") @Size(min = 8, max = 160) String key,
                                 @Valid @RequestBody ChargeBody b) {
        return service.charge(key, new PaymentService.Charge(b.bookingId(), b.customerId(), b.gymId(), b.ownerId(),
                b.amount(), b.currency(), b.method(), b.simulate()));
    }

    @PostMapping("/internal/payments/refunds")
    Map<String, Boolean> refund(@Valid @RequestBody RefundBody b) {
        return Map.of("refunded", service.refund(b.bookingId()));
    }

    @GetMapping("/api/admin/payments")
    List<Payment> payments() {
        return service.recent();
    }

    @GetMapping("/api/admin/commission")
    Map<String, BigDecimal> commission() {
        return Map.of("ratePercent", service.rate());
    }

    @PostMapping("/api/admin/commission")
    CommissionSetting setCommission(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RateBody b) {
        return service.setRate(SecuritySupport.userId(jwt), b.ratePercent());
    }
}
