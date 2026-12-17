package com.gymflex.payment;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    List<Payment> findTop100ByOrderByCreatedAtDesc();

    @Query("select p from Payment p where p.bookingId = :booking and p.status in ('SUCCEEDED','REFUNDED')")
    Optional<Payment> findCharge(@Param("booking") UUID bookingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.bookingId = :booking and p.status in ('SUCCEEDED','REFUNDED')")
    Optional<Payment> lockCharge(@Param("booking") UUID bookingId);
}
