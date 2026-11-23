package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.Achievement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Shared achievement definition catalogue. Definitions are seeded at startup. */
public interface AchievementRepository extends JpaRepository<Achievement, UUID> {

    Optional<Achievement> findByCode(String code);

    List<Achievement> findAllByOrderBySortOrderAscNameAsc();
}
