package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchStatus;

public record MatchSummaryResponse(
        String id,
        String name,
        MatchStatus status,
        int currentInnings,
        int totalRuns,
        int totalWickets,
        int legalBalls
) {
    public static MatchSummaryResponse from(Match match) {
        return new MatchSummaryResponse(
                match.getId(),
                match.getName(),
                match.getStatus(),
                match.getCurrentInnings(),
                match.getTotalRuns(),
                match.getTotalWickets(),
                match.getLegalBalls()
        );
    }
}
