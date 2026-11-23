package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.NotificationDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.UUID;

/** Delivery audit storage; the unique dedupe key prevents repeat notifications. */
public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, UUID> {

    boolean existsByDedupeKey(String dedupeKey);

    /** Bulk retention cleanup; only rows older than the cutoff are removed. */
    @Modifying
    @Query("delete from NotificationDelivery d where d.createdAt < :cutoff")
    int deleteByCreatedAtBefore(@Param("cutoff") LocalDateTime cutoff);
}
