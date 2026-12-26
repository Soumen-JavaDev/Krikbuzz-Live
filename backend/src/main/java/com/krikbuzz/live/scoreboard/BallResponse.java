package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;

import java.time.Instant;

public record BallResponse(
        String type,
        int seq,
        int cycle,
        int innings,
        int overNumber,
        int ballNumber,
        int runs,
        int extras,
        ExtraType extraType,
        int totalRuns,
        boolean wicket,
        DismissalType dismissalType,
        String batterName,
        String bowlerName,
        String commentary,
        String commentarySource,
        Instant createdAt
) {
    public static BallResponse from(Ball ball) {
        return new BallResponse(
                "ball",
                ball.getSeq(),
                ball.getCycle(),
                ball.getInnings(),
                ball.getOverNumber(),
                ball.getBallNumber(),
                ball.getRuns(),
                ball.getExtras(),
                ball.getExtraType(),
                ball.getRuns() + ball.getExtras(),
                ball.isWicket(),
                ball.getDismissalType(),
                ball.getBatterName(),
                ball.getBowlerName(),
                ball.getCommentary(),
                ball.getCommentarySource(),
                ball.getCreatedAt()
        );
    }
}
