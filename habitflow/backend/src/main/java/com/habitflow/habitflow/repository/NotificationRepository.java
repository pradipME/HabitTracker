package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Every notification query is scoped to the owning user id. */
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

    List<Notification> findAllByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    List<Notification> findAllByUserIdAndReadFalse(UUID userId);

    long countByUserIdAndReadFalse(UUID userId);
}
