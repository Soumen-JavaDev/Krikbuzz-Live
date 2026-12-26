package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchStatus;

public record MatchSummaryResponse(
        String id,
        String name,
        MatchStatus status,
        int cycle,
        int currentInnings,
        int totalRuns,
        int totalWickets,
        int legalBalls,
        Integer firstInningsRuns,
        Integer firstInningsWickets,
        boolean currentOverStarted,
        String currentBatter,
        String currentBowler,
        int fours,
        int sixes,
        int extrasTotal
) {
    public static MatchSummaryResponse from(Match match) {
        return new MatchSummaryResponse(
                match.getId(),
                match.getName(),
                match.getStatus(),
                match.getCycle(),
                match.getCurrentInnings(),
                match.getTotalRuns(),
                match.getTotalWickets(),
                match.getLegalBalls(),
                match.getFirstInningsRuns(),
                match.getFirstInningsWickets(),
                (match.getLegalBalls() % 6) != 0,
                null,
                null,
                0,
                0,
                0
        );
    }
}
