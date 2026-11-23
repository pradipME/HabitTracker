package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.GamificationProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistent XP/level state with a row lock used while awarding achievements. */
public interface GamificationProfileRepository extends JpaRepository<GamificationProfile, UUID> {

    Optional<GamificationProfile> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from GamificationProfile p where p.user.id = :userId")
    Optional<GamificationProfile> findByUserIdForUpdate(@Param("userId") UUID userId);

    @Query("select p from GamificationProfile p join fetch p.user order by p.totalXp desc, p.unlockedAchievements desc")
    List<GamificationProfile> findLeaderboard();

    /** Bounded leaderboard page; total count is obtained separately via {@code count()}. */
    @Query("select p from GamificationProfile p join fetch p.user order by p.totalXp desc, p.unlockedAchievements desc")
    List<GamificationProfile> findLeaderboard(Pageable pageable);
}
