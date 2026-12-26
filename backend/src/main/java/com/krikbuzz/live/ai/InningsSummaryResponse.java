package com.krikbuzz.live.ai;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InningsSummaryResponse(
        String type,
        UUID id,
        String matchId,
        int cycle,
        int innings,
        int totalRuns,
        int totalWickets,
        int legalBalls,
        List<String> highlights,
        String source,
        Instant createdAt
) {
    public static InningsSummaryResponse from(InningsSummaryEntity entity) {
        return new InningsSummaryResponse(
                "innings_summary",
                entity.getId(),
                entity.getMatchId(),
                entity.getCycle(),
                entity.getInnings(),
                entity.getTotalRuns(),
                entity.getTotalWickets(),
                entity.getLegalBalls(),
                List.of(entity.getHighlight1(), entity.getHighlight2(), entity.getHighlight3()),
                entity.getSource(),
                entity.getCreatedAt()
        );
    }
}
