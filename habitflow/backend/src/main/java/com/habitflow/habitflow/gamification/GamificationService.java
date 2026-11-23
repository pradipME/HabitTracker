package com.habitflow.habitflow.gamification;

import com.habitflow.habitflow.dto.GamificationProfileResponse;
import com.habitflow.habitflow.dto.LeaderboardEntryResponse;
import com.habitflow.habitflow.dto.LeaderboardResponse;
import com.habitflow.habitflow.entity.GamificationProfile;
import com.habitflow.habitflow.entity.User;
import com.habitflow.habitflow.exception.InvalidSettingException;
import com.habitflow.habitflow.exception.UnauthenticatedException;
import com.habitflow.habitflow.repository.AchievementRepository;
import com.habitflow.habitflow.repository.GamificationProfileRepository;
import com.habitflow.habitflow.repository.UserAchievementRepository;
import com.habitflow.habitflow.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Gamification profile and privacy-safe leaderboard. */
@Service
@Transactional
public class GamificationService {

    private static final int DEFAULT_LEADERBOARD_LIMIT = 20;
    private static final int MAX_LEADERBOARD_LIMIT = 100;

    private final GamificationProfileRepository profileRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final AchievementRepository achievementRepository;
    private final UserRepository userRepository;
    private final AchievementEngine achievementEngine;

    public GamificationService(
            GamificationProfileRepository profileRepository,
            UserAchievementRepository userAchievementRepository,
            AchievementRepository achievementRepository,
            UserRepository userRepository,
            AchievementEngine achievementEngine
    ) {
        this.profileRepository = profileRepository;
        this.userAchievementRepository = userAchievementRepository;
        this.achievementRepository = achievementRepository;
        this.userRepository = userRepository;
        this.achievementEngine = achievementEngine;
    }

    public GamificationProfileResponse getProfile(UUID userId) {
        GamificationProfile profile = achievementEngine.ensureProfile(userId);
        if (profile.getLastEvaluatedAt() == null) {
            achievementEngine.evaluateAll(userId);
            profile = achievementEngine.ensureProfile(userId);
        }

        User user = userRepository.findById(userId).orElseThrow(UnauthenticatedException::new);
        int totalAchievements = (int) achievementRepository.count();
        return new GamificationProfileResponse(
                userId,
                profile.getLevel(),
                profile.getTotalXp(),
                AchievementLevelRules.xpIntoLevel(profile.getTotalXp()),
                AchievementLevelRules.nextLevelThreshold(profile.getTotalXp()),
                AchievementLevelRules.xpToNextLevel(profile.getTotalXp()),
                AchievementLevelRules.progressToNextLevelPercentage(profile.getTotalXp()),
                profile.getUnlockedAchievements(),
                totalAchievements,
                userAchievementRepository.findRecentByUserId(userId).stream()
                        .limit(5)
                        .map(AchievementMapper::toUnlocked)
                        .toList(),
                user.getTimezone()
        );
    }

    public LeaderboardResponse getLeaderboard(Integer requestedLimit) {
        int limit = requestedLimit == null ? DEFAULT_LEADERBOARD_LIMIT : requestedLimit;
        if (limit < 1 || limit > MAX_LEADERBOARD_LIMIT) {
            throw new InvalidSettingException("Leaderboard limit must be between 1 and " + MAX_LEADERBOARD_LIMIT + ".");
        }

        // Only load the requested page; the inclusive total comes from a separate count query.
        List<GamificationProfile> ranked = profileRepository.findLeaderboard(PageRequest.of(0, limit));
        List<LeaderboardEntryResponse> entries = new ArrayList<>();
        for (int index = 0; index < ranked.size(); index++) {
            GamificationProfile profile = ranked.get(index);
            User user = profile.getUser();
            entries.add(new LeaderboardEntryResponse(
                    index + 1,
                    user.getId(),
                    displayName(user.getFullName()),
                    user.getAvatarUrl(),
                    profile.getLevel(),
                    profile.getTotalXp(),
                    profile.getUnlockedAchievements()
            ));
        }
        return new LeaderboardResponse(entries, Math.toIntExact(profileRepository.count()));
    }

    /** First name plus a last initial avoids exposing full names on a public board. */
    private String displayName(String fullName) {
        String trimmed = fullName == null ? "" : fullName.trim();
        if (trimmed.isEmpty()) {
            return "HabitFan";
        }
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        String lastInitial = parts[parts.length - 1].substring(0, 1).toUpperCase(Locale.ROOT);
        return parts[0] + " " + lastInitial + ".";
    }
}
