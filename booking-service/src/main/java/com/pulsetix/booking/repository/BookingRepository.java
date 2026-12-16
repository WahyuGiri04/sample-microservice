package com.pulsetix.booking.repository;

import com.pulsetix.booking.domain.BookingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<BookingEntity, UUID> {

    Optional<BookingEntity> findByIdempotencyKey(String idempotencyKey);

    List<BookingEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    @Query(value = "SELECT available_quota FROM catalog.ticket_tiers WHERE id = :tierId FOR UPDATE", nativeQuery = true)
    Optional<Integer> lockTierQuotaForUpdate(@Param("tierId") UUID tierId);

    @Modifying
    @Query(value = """
            UPDATE catalog.ticket_tiers
            SET available_quota = available_quota - :quantity
            WHERE id = :tierId AND available_quota >= :quantity
            """, nativeQuery = true)
    int decrementTierQuota(@Param("tierId") UUID tierId, @Param("quantity") int quantity);

    @Modifying
    @Query(value = """
            INSERT INTO booking.bookings (
                id, idempotency_key, user_id, event_id, tier_id, event_category,
                quantity, unit_price, total_amount, status, failure_reason, created_at, updated_at
            ) VALUES (
                :id, :idempotencyKey, :userId, :eventId, :tierId, :eventCategory,
                :quantity, :unitPrice, :totalAmount, :status, :failureReason, :createdAt, :updatedAt
            )
            ON CONFLICT (idempotency_key) DO NOTHING
            """, nativeQuery = true)
    int insertBookingIdempotent(
            @Param("id") UUID id,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("userId") String userId,
            @Param("eventId") UUID eventId,
            @Param("tierId") UUID tierId,
            @Param("eventCategory") String eventCategory,
            @Param("quantity") int quantity,
            @Param("unitPrice") BigDecimal unitPrice,
            @Param("totalAmount") BigDecimal totalAmount,
            @Param("status") String status,
            @Param("failureReason") String failureReason,
            @Param("createdAt") Instant createdAt,
            @Param("updatedAt") Instant updatedAt
    );
}
