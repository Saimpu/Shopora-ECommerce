package com.thecodereveal.shopease.repositories;

import com.thecodereveal.shopease.entities.OrderRefund;
import com.thecodereveal.shopease.entities.RefundStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRefundRepository extends JpaRepository<OrderRefund, UUID> {
    Optional<OrderRefund> findByOrderId(UUID orderId);
    Optional<OrderRefund> findByStripeRefundId(String stripeRefundId);
    Optional<OrderRefund> findFirstByPaymentIntentId(String paymentIntentId);
    long countByStatus(RefundStatus status);

    @Query("select coalesce(sum(r.amount), 0) from OrderRefund r where r.status = :status")
    java.math.BigDecimal sumAmountByStatus(@Param("status") RefundStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from OrderRefund r where r.id = :id")
    Optional<OrderRefund> findByIdForUpdate(@Param("id") UUID id);

    @Query("select r.id from OrderRefund r where " +
            "(r.status = :pending and (r.nextAttemptAt is null or r.nextAttemptAt <= :now)) or " +
            "(r.status = :processing and r.updatedAt <= :staleBefore) order by r.createdAt")
    List<UUID> findDueIds(@Param("pending") RefundStatus pending,
                          @Param("processing") RefundStatus processing,
                          @Param("now") Date now,
                          @Param("staleBefore") Date staleBefore,
                          Pageable pageable);
}
