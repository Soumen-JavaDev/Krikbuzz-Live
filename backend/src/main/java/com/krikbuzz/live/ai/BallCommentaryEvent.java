package com.krikbuzz.live.ai;

import com.krikbuzz.live.scoreboard.BallResponse;

public record BallCommentaryEvent(
        String matchId,
        String matchName,
        int innings,
        int totalRuns,
        int totalWickets,
        int legalBalls,
        BallResponse ball
) {
}
