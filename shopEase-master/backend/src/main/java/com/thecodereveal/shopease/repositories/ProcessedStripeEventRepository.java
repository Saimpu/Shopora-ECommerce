package com.thecodereveal.shopease.repositories;

import com.thecodereveal.shopease.entities.ProcessedStripeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

public interface ProcessedStripeEventRepository extends JpaRepository<ProcessedStripeEvent, String> {
    @Modifying
    @Transactional
    @Query(value = "insert into processed_stripe_event(event_id,event_type,processed_at) " +
            "values (:id,:type,:processedAt) on conflict (event_id) do nothing", nativeQuery = true)
    int claimIfNew(@Param("id") String eventId,
                   @Param("type") String eventType,
                   @Param("processedAt") Date processedAt);
}
