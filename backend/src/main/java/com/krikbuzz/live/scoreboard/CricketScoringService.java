package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ai.BallCommentaryEvent;
import com.krikbuzz.live.ai.InningsCompletedEvent;
import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import com.krikbuzz.live.prediction.PredictionService;
import com.krikbuzz.live.websocket.BallRecordedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CricketScoringService {

    public static final String DEMO_MATCH_ID = "demo";
    private static final int BALLS_PER_OVER = 6;
    private static final int OVERS_PER_INNINGS = 20;
    private static final int WICKETS_PER_INNINGS = 10;

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final PredictionService predictionService;

    public CricketScoringService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            ApplicationEventPublisher eventPublisher,
            PredictionService predictionService
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.eventPublisher = eventPublisher;
        this.predictionService = predictionService;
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
        int deliveryCycle = match.getCycle();
        int deliveryInnings = match.getCurrentInnings();

        Ball ball = new Ball(
                matchId,
                nextSeq,
                deliveryCycle,
                deliveryInnings,
                overNumber,
                ballNumber,
                request.runs(),
                request.extras(),
                extraType,
                request.wicket(),
                request.dismissalType(),
                request.batterName(),
                request.bowlerName()
        );

        ballRepository.saveAndFlush(ball);

        match.setTotalRuns(match.getTotalRuns() + request.runs() + request.extras());
        if (request.wicket()) {
            match.setTotalWickets(match.getTotalWickets() + 1);
        }
        if (legal) {
            match.setLegalBalls(match.getLegalBalls() + 1);
        }

        BallResponse response = BallResponse.from(ball);
        boolean inningsEnded = advanceInningsIfComplete(match);
        InningsCompletedEvent inningsCompletedEvent = null;
        if (inningsEnded) {
            inningsCompletedEvent = new InningsCompletedEvent(
                    matchId,
                    match.getName(),
                    deliveryCycle,
                    deliveryInnings,
                    match.getCurrentInnings() == 2 && match.getFirstInningsRuns() != null
                            ? match.getFirstInningsRuns()
                            : ballRunsBeforeReset(match, ball, deliveryCycle, deliveryInnings),
                    match.getCurrentInnings() == 2 && match.getFirstInningsWickets() != null
                            ? match.getFirstInningsWickets()
                            : ballWicketsBeforeReset(match, ball, deliveryCycle, deliveryInnings),
                    ballLegalBallsBeforeReset(matchId, deliveryCycle, deliveryInnings)
            );
        }
        matchRepository.save(match);
        predictionService.scoreCompletedOver(matchId, deliveryCycle, deliveryInnings, ball.getOverNumber());
        eventPublisher.publishEvent(new BallRecordedEvent(matchId, response));
        eventPublisher.publishEvent(new BallCommentaryEvent(matchId, response));
        if (inningsCompletedEvent != null) {
            eventPublisher.publishEvent(inningsCompletedEvent);
        }
        return response;
    }

    private int ballRunsBeforeReset(Match match, Ball ball, int cycle, int innings) {
        return ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc(match.getId(), cycle, innings).stream()
                .mapToInt(b -> b.getRuns() + b.getExtras())
                .sum();
    }

    private int ballWicketsBeforeReset(Match match, Ball ball, int cycle, int innings) {
        return (int) ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc(match.getId(), cycle, innings).stream()
                .filter(Ball::isWicket)
                .count();
    }

    private int ballLegalBallsBeforeReset(String matchId, int cycle, int innings) {
        return (int) ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc(matchId, cycle, innings).stream()
                .filter(Ball::isLegalBall)
                .count();
    }

    private boolean advanceInningsIfComplete(Match match) {
        boolean allOut = match.getTotalWickets() >= WICKETS_PER_INNINGS;
        boolean oversComplete = match.getLegalBalls() >= OVERS_PER_INNINGS * BALLS_PER_OVER;
        if (!allOut && !oversComplete) {
            return false;
        }

        if (match.getCurrentInnings() == 1) {
            match.setFirstInningsRuns(match.getTotalRuns());
            match.setFirstInningsWickets(match.getTotalWickets());
            match.setCurrentInnings(2);
            match.setTotalRuns(0);
            match.setTotalWickets(0);
            match.setLegalBalls(0);
        } else if (DEMO_MATCH_ID.equals(match.getId())) {
            // The demo match loops forever so fans always see a live match, with a fresh cycle
            // to avoid collisions with earlier loops' overs and predictions.
            match.setCycle(match.getCycle() + 1);
            match.setCurrentInnings(1);
            match.setFirstInningsRuns(null);
            match.setFirstInningsWickets(null);
            match.setTotalRuns(0);
            match.setTotalWickets(0);
            match.setLegalBalls(0);
        } else {
            match.setStatus(MatchStatus.COMPLETED);
        }
        return true;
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
