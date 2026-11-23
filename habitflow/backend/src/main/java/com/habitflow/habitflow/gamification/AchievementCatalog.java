package com.habitflow.habitflow.gamification;

import com.habitflow.habitflow.entity.Achievement;
import com.habitflow.habitflow.entity.AchievementCategory;
import com.habitflow.habitflow.entity.AchievementCriteria;

import java.util.UUID;

/**
 * Authoritative, immutable achievement definitions. Stable UUIDs and codes keep unlock records
 * valid across restarts and schema recreation.
 */
public enum AchievementCatalog {
    FIRST_COMPLETION(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1001"),
            "FIRST_HABIT_COMPLETED",
            "First Habit Completed",
            "Complete your first scheduled habit.",
            "check-circle",
            AchievementCategory.FOUNDATION,
            50,
            AchievementCriteria.TOTAL_COMPLETIONS,
            1,
            "Complete 1 scheduled habit.",
            1
    ),
    STREAK_3(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1002"),
            "STREAK_3_DAYS",
            "3-Day Streak",
            "Show up on schedule three days in a row.",
            "flame",
            AchievementCategory.STREAK,
            100,
            AchievementCriteria.LONGEST_STREAK,
            3,
            "Reach a 3-day streak on one habit.",
            2
    ),
    STREAK_7(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1003"),
            "STREAK_7_DAYS",
            "7-Day Streak",
            "Keep a full week of scheduled completions.",
            "flame",
            AchievementCategory.STREAK,
            200,
            AchievementCriteria.LONGEST_STREAK,
            7,
            "Reach a 7-day streak on one habit.",
            3
    ),
    STREAK_30(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1004"),
            "STREAK_30_DAYS",
            "30-Day Streak",
            "Build a month-long streak on a single habit.",
            "flame",
            AchievementCategory.STREAK,
            500,
            AchievementCriteria.LONGEST_STREAK,
            30,
            "Reach a 30-day streak on one habit.",
            4
    ),
    COMPLETIONS_100(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1005"),
            "COMPLETIONS_100",
            "100 Habit Completions",
            "Log one hundred scheduled completions.",
            "trending-up",
            AchievementCategory.MILESTONE,
            250,
            AchievementCriteria.TOTAL_COMPLETIONS,
            100,
            "Complete 100 scheduled habit days.",
            5
    ),
    COMPLETIONS_500(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1006"),
            "COMPLETIONS_500",
            "500 Habit Completions",
            "Log five hundred scheduled completions.",
            "trending-up",
            AchievementCategory.MILESTONE,
            750,
            AchievementCriteria.TOTAL_COMPLETIONS,
            500,
            "Complete 500 scheduled habit days.",
            6
    ),
    COMPLETIONS_1000(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1007"),
            "COMPLETIONS_1000",
            "1000 Habit Completions",
            "Reach four figures of scheduled completions.",
            "trending-up",
            AchievementCategory.MILESTONE,
            1500,
            AchievementCriteria.TOTAL_COMPLETIONS,
            1000,
            "Complete 1000 scheduled habit days.",
            7
    ),
    FIRST_GOAL(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1008"),
            "FIRST_GOAL_COMPLETED",
            "First Goal Completed",
            "Reach a goal using real tracked progress.",
            "target",
            AchievementCategory.GOAL,
            150,
            AchievementCriteria.COMPLETED_GOALS,
            1,
            "Complete 1 goal.",
            8
    ),
    TEN_IN_ONE_DAY(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1009"),
            "TEN_HABITS_ONE_DAY",
            "10 Habits Completed in One Day",
            "Complete ten scheduled habits on the same day.",
            "zap",
            AchievementCategory.MILESTONE,
            300,
            AchievementCriteria.MAX_COMPLETIONS_IN_DAY,
            10,
            "Complete 10 scheduled habits in one calendar day.",
            9
    ),
    CONSISTENCY_30(
            UUID.fromString("8d1f2c40-3a91-4e6b-9a70-0c7e8f2f1010"),
            "CONSISTENCY_30_DAYS",
            "30-Day Consistency Milestone",
            "Complete at least 80% of scheduled habits over 30 days.",
            "award",
            AchievementCategory.CONSISTENCY,
            600,
            AchievementCriteria.ROLLING_CONSISTENCY,
            80,
            "Complete at least 80% of scheduled habits in the last 30 days.",
            10
    );

    private final UUID id;
    private final String code;
    private final String name;
    private final String description;
    private final String icon;
    private final AchievementCategory category;
    private final int xpReward;
    private final AchievementCriteria criteria;
    private final int criteriaTarget;
    private final String criteriaDescription;
    private final int sortOrder;

    AchievementCatalog(
            UUID id,
            String code,
            String name,
            String description,
            String icon,
            AchievementCategory category,
            int xpReward,
            AchievementCriteria criteria,
            int criteriaTarget,
            String criteriaDescription,
            int sortOrder
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.category = category;
        this.xpReward = xpReward;
        this.criteria = criteria;
        this.criteriaTarget = criteriaTarget;
        this.criteriaDescription = criteriaDescription;
        this.sortOrder = sortOrder;
    }

    public UUID id() {
        return id;
    }

    public String code() {
        return code;
    }

    public String displayName() {
        return name;
    }

    public String description() {
        return description;
    }

    public String icon() {
        return icon;
    }

    public AchievementCategory category() {
        return category;
    }

    public int xpReward() {
        return xpReward;
    }

    public AchievementCriteria criteria() {
        return criteria;
    }

    public int criteriaTarget() {
        return criteriaTarget;
    }

    public String criteriaDescription() {
        return criteriaDescription;
    }

    public int sortOrder() {
        return sortOrder;
    }

    public Achievement toEntity() {
        return new Achievement(
                id,
                code,
                name,
                description,
                icon,
                category,
                xpReward,
                criteria,
                criteriaTarget,
                criteriaDescription,
                sortOrder
        );
    }
}
