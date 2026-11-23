package com.habitflow.habitflow.dto;

import java.util.List;

/** Dashboard-friendly rollup of the signed-in user's goals. */
public record GoalSummaryResponse(
        String timezone,
        int totalGoals,
        int activeGoals,
        int completedGoals,
        int failedGoals,
        int cancelledGoals,
        double overallProgressPercentage,
        List<GoalResponse> activeGoalsPreview,
        List<GoalResponse> upcomingDeadlines,
        List<GoalResponse> recentlyCompleted
) {
}
