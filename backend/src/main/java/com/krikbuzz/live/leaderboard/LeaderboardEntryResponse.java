package com.krikbuzz.live.leaderboard;

import java.util.UUID;

public record LeaderboardEntryResponse(
        int rank,
        UUID userId,
        String name,
        int points,
        int correctPredictions,
        int totalPredictions
) {
}
