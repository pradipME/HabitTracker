package com.habitflow.habitflow.gamification;

/**
 * Transparent cumulative XP ladder: a level L starts at 40 × L × (L − 1) lifetime XP.
 * Level 1 starts at 0, level 2 at 80, level 3 at 240, level 4 at 480, and so on without a cap.
 */
public final class AchievementLevelRules {

    private static final int XP_PER_LEVEL_STEP = 40;

    private AchievementLevelRules() {
    }

    public static int levelFor(int totalXp) {
        if (totalXp <= 0) {
            return 1;
        }
        double raw = (1.0 + Math.sqrt(1.0 + (4.0 * totalXp) / XP_PER_LEVEL_STEP)) / 2.0;
        return Math.max(1, (int) Math.floor(raw));
    }

    public static int thresholdForLevel(int level) {
        int safeLevel = Math.max(1, level);
        return XP_PER_LEVEL_STEP * safeLevel * (safeLevel - 1);
    }

    public static int xpIntoLevel(int totalXp) {
        return Math.max(0, totalXp - thresholdForLevel(levelFor(totalXp)));
    }

    public static int nextLevelThreshold(int totalXp) {
        return thresholdForLevel(levelFor(totalXp) + 1);
    }

    public static int xpToNextLevel(int totalXp) {
        return Math.max(0, nextLevelThreshold(totalXp) - totalXp);
    }

    public static double progressToNextLevelPercentage(int totalXp) {
        int level = levelFor(totalXp);
        int span = thresholdForLevel(level + 1) - thresholdForLevel(level);
        if (span <= 0) {
            return 100.0;
        }
        return Math.min(100.0, Math.max(0.0, (totalXp - thresholdForLevel(level)) * 100.0 / span));
    }
}
