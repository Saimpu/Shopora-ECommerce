package com.thecodereveal.shopease.repositories;

import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.entities.Order;
import com.thecodereveal.shopease.entities.OrderStatus;
import com.thecodereveal.shopease.entities.PaymentStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepository
        extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {

    List<Order> findByUserOrderByOrderDateDesc(User user);

    Optional<Order> findByIdAndUserId(
            UUID orderId, UUID userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(
            @Param("id") UUID id
    );

    boolean existsByAddressId(UUID addressId);

    @Query("select o.id from Order o where o.orderStatus = :orderStatus and o.orderDate <= :cutoff " +
            "and o.payment.paymentStatus in :paymentStatuses and upper(o.paymentMethod) <> 'COD' order by o.orderDate asc")
    List<UUID> findExpiredUnpaidOnlineOrderIds(
            @Param("orderStatus") OrderStatus orderStatus,
            @Param("cutoff") Date cutoff,
            @Param("paymentStatuses") Collection<PaymentStatus> paymentStatuses,
            Pageable pageable);

    @EntityGraph(attributePaths = {"user", "refund", "orderItemList", "orderItemList.product"})
    Optional<Order> findWithUserAndRefundById(UUID id);

    long countByOrderStatus(com.thecodereveal.shopease.entities.OrderStatus orderStatus);

    long countByCodConfirmedAtIsNotNull();

    @org.springframework.data.jpa.repository.Query("select coalesce(sum(p.amount), 0) from Payment p where p.paymentStatus = :status")
    java.math.BigDecimal sumPaymentAmounts(@org.springframework.data.repository.query.Param("status") com.thecodereveal.shopease.entities.PaymentStatus status);
}
