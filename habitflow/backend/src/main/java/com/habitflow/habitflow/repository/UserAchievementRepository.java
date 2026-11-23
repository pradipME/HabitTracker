package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.UserAchievement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Permanent per-user unlock records. */
public interface UserAchievementRepository extends JpaRepository<UserAchievement, UUID> {

    boolean existsByUserIdAndAchievementId(UUID userId, UUID achievementId);

    @Query("select ua from UserAchievement ua join fetch ua.achievement where ua.user.id = :userId")
    List<UserAchievement> findAllByUserIdWithAchievement(@Param("userId") UUID userId);

    @Query("select ua from UserAchievement ua join fetch ua.achievement where ua.user.id = :userId order by ua.unlockedAt desc")
    List<UserAchievement> findRecentByUserId(@Param("userId") UUID userId);
}
