package com.habitflow.habitflow.dto;

import java.util.List;

public record LeaderboardResponse(
        List<LeaderboardEntryResponse> entries,
        int totalParticipants
) {
}
