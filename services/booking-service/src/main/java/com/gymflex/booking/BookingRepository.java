package com.gymflex.booking;

import com.gymflex.booking.domain.BookingStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    Optional<Booking> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);
    Optional<Booking> findByIdAndCustomerId(UUID id, UUID customerId);
    List<Booking> findTop100ByCustomerIdOrderByStartAtDesc(UUID customerId);
    long countByCustomerIdAndStatus(UUID customerId, BookingStatus status);
    List<Booking> findTop50ByRefundStatus(String refundStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> lockById(@Param("id") UUID id);

    /** SKIP LOCKED lets several replicas sweep at once without blocking or double-releasing. */
    @Query(value = """
            SELECT * FROM bookings WHERE status = 'HELD' AND hold_expires_at < :now
            ORDER BY hold_expires_at LIMIT 100 FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<Booking> lockExpiredHolds(@Param("now") Instant now);
}
