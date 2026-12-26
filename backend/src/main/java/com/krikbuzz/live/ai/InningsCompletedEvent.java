package com.krikbuzz.live.ai;

public record InningsCompletedEvent(
        String matchId,
        String matchName,
        int cycle,
        int innings,
        int totalRuns,
        int totalWickets,
        int legalBalls
) {
}
