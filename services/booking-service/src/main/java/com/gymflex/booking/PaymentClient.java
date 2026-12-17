package com.gymflex.booking;

import com.gymflex.common.ApiException;
import java.math.BigDecimal;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PaymentClient {
    private static final Logger log = LoggerFactory.getLogger(PaymentClient.class);

    public record Charge(UUID bookingId, UUID customerId, UUID gymId, UUID ownerId, BigDecimal amount,
                         String currency, String method, String simulate) {}
    public record Result(UUID paymentId, String status) {}
    record RefundRequest(UUID bookingId) {}
    record RefundResult(boolean refunded) {}

    private final RestClient http;

    PaymentClient(RestClient.Builder builder, @Value("${gymflex.payment-service-url}") String url,
                  @Value("${gymflex.internal-token}") String token) {
        this.http = HttpClients.internal(builder.clone(), url, token);
    }

    public Result charge(String idempotencyKey, Charge charge) {
        try {
            return http.post().uri("/internal/payments").header("Idempotency-Key", idempotencyKey)
                    .body(charge).retrieve().body(Result.class);
        } catch (RestClientException e) {
            // Outcome unknown. The caller retries with the SAME key, so no second charge can happen.
            log.error("payment-service charge failed: {}", e.getClass().getSimpleName());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_UNCONFIRMED",
                    "Payment could not be confirmed. Retry; you will not be charged twice.");
        }
    }

    /** Safe to repeat. Returns false when there was nothing to refund. Throws if the outcome is unknown. */
    public boolean refund(UUID bookingId) {
        RefundResult r = http.post().uri("/internal/payments/refunds").body(new RefundRequest(bookingId))
                .retrieve().body(RefundResult.class);
        return r != null && r.refunded();
    }
}
