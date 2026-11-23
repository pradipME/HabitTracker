package com.habitflow.habitflow.entity;

/** Metric evaluated by the achievement engine. Every metric comes from real activity records. */
public enum AchievementCriteria {
    TOTAL_COMPLETIONS,
    LONGEST_STREAK,
    COMPLETED_GOALS,
    MAX_COMPLETIONS_IN_DAY,
    ROLLING_CONSISTENCY
}
