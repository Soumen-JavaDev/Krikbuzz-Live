package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ai.BallCommentaryEvent;
import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import com.krikbuzz.live.websocket.LiveBallHub;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CricketScoringService {

    private static final int BALLS_PER_OVER = 6;
    private static final int OVERS_PER_INNINGS = 20;
    private static final int WICKETS_PER_INNINGS = 10;

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final LiveBallHub liveBallHub;
    private final ApplicationEventPublisher eventPublisher;

    public CricketScoringService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            LiveBallHub liveBallHub,
            ApplicationEventPublisher eventPublisher
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.liveBallHub = liveBallHub;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public BallResponse recordDelivery(String matchId, DeliveryRequest request) {
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        if (match.getStatus() == MatchStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "Match is completed");
        }

        validate(request);

        int nextSeq = ballRepository.findTopByMatchIdOrderBySeqDesc(matchId)
                .map(ball -> ball.getSeq() + 1)
                .orElse(1);

        ExtraType extraType = request.extraType() == null ? ExtraType.NONE : request.extraType();
        int nextLegalBall = match.getLegalBalls();
        int overNumber = (nextLegalBall / BALLS_PER_OVER) + 1;
        int ballNumber = (nextLegalBall % BALLS_PER_OVER) + 1;
        boolean legal = extraType != ExtraType.WIDE && extraType != ExtraType.NO_BALL;

        Ball ball = new Ball(
                matchId,
                nextSeq,
                match.getCurrentInnings(),
                overNumber,
                ballNumber,
                request.runs(),
                request.extras(),
                extraType,
                request.wicket(),
                request.dismissalType()
        );

        ballRepository.saveAndFlush(ball);

        match.setTotalRuns(match.getTotalRuns() + request.runs() + request.extras());
        if (request.wicket()) {
            match.setTotalWickets(match.getTotalWickets() + 1);
        }
        if (legal) {
            match.setLegalBalls(match.getLegalBalls() + 1);
        }

        advanceInningsIfComplete(match);
        matchRepository.save(match);

        BallResponse response = BallResponse.from(ball);
        liveBallHub.broadcast(matchId, response);
        if (isCommentaryWorthy(response)) {
            eventPublisher.publishEvent(new BallCommentaryEvent(
                    matchId,
                    match.getName(),
                    match.getCurrentInnings(),
                    match.getTotalRuns(),
                    match.getTotalWickets(),
                    match.getLegalBalls(),
                    response
            ));
        }
        return response;
    }

    private boolean isCommentaryWorthy(BallResponse ball) {
        return ball.wicket()
                || ball.totalRuns() >= 4
                || (ball.extraType() != ExtraType.WIDE
                && ball.extraType() != ExtraType.NO_BALL
                && ball.ballNumber() == BALLS_PER_OVER);
    }

    private void advanceInningsIfComplete(Match match) {
        boolean allOut = match.getTotalWickets() >= WICKETS_PER_INNINGS;
        boolean oversComplete = match.getLegalBalls() >= OVERS_PER_INNINGS * BALLS_PER_OVER;
        if (!allOut && !oversComplete) {
            return;
        }

        if (match.getCurrentInnings() == 1) {
            match.setCurrentInnings(2);
            match.setTotalRuns(0);
            match.setTotalWickets(0);
            match.setLegalBalls(0);
        } else {
            match.setCurrentInnings(1);
            match.setTotalRuns(0);
            match.setTotalWickets(0);
            match.setLegalBalls(0);
        }
    }

    private void validate(DeliveryRequest request) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Delivery request is required");
        }
        if (request.runs() < 0 || request.extras() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Runs and extras must not be negative");
        }

        ExtraType extraType = request.extraType() == null ? ExtraType.NONE : request.extraType();
        switch (extraType) {
            case NONE -> {
                if (request.extras() != 0) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Extra runs require an extra type");
                }
            }
            case WIDE -> {
                if (request.runs() != 0 || request.extras() < 1) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Wide deliveries require extra runs and no batter runs");
                }
            }
            case NO_BALL -> {
                if (request.extras() < 1) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "No-ball deliveries require at least one extra run");
                }
            }
            case BYE, LEG_BYE -> {
                if (request.runs() != 0 || request.extras() < 1) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Byes and leg-byes must be extra runs only");
                }
            }
        }

        if (request.wicket() != (request.dismissalType() != null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Wickets require exactly one dismissal type");
        }
        if (request.wicket() && !isDismissalAllowed(extraType, request.dismissalType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Dismissal type is not allowed for this delivery");
        }
    }

    private boolean isDismissalAllowed(ExtraType extraType, DismissalType dismissalType) {
        return switch (extraType) {
            case NONE -> true;
            case WIDE -> dismissalType == DismissalType.RUN_OUT
                    || dismissalType == DismissalType.STUMPED
                    || dismissalType == DismissalType.HIT_WICKET;
            case NO_BALL, BYE, LEG_BYE -> dismissalType == DismissalType.RUN_OUT;
        };
    }
}
