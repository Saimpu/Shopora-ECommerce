package com.thecodereveal.shopease.repositories;

import com.thecodereveal.shopease.entities.EmailNotificationOutbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmailNotificationOutboxRepository extends JpaRepository<EmailNotificationOutbox, UUID> {
    boolean existsByOrderIdAndEventTypeAndDedupeKey(UUID orderId, String eventType, String dedupeKey);

    @Query("select n.id from EmailNotificationOutbox n where n.status in ('PENDING','SENDING') and n.nextAttemptAt <= :now order by n.createdAt")
    List<UUID> findDueIds(@Param("now") Date now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from EmailNotificationOutbox n where n.id = :id")
    Optional<EmailNotificationOutbox> findByIdForUpdate(@Param("id") UUID id);
}
