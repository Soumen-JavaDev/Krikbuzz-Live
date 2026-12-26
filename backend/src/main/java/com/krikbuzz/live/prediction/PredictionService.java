package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import com.krikbuzz.live.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PredictionService {
    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;
    private final BallRepository ballRepository;

    public PredictionService(
            MatchRepository matchRepository,
            PredictionRepository predictionRepository,
            BallRepository ballRepository
    ) {
        this.matchRepository = matchRepository;
        this.predictionRepository = predictionRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional
    public PredictionRecordResponse submit(
            String matchId,
            PredictionRequest request,
            UserPrincipal principal
    ) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Prediction request is required");
        }
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        if (match.getStatus() != MatchStatus.LIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Predictions are only available for live matches");
        }
        if (request.innings() != match.getCurrentInnings()) {
            throw new ApiException(HttpStatus.CONFLICT, "Predictions are only available for the current innings");
        }
        if (request.over() < (match.getLegalBalls() / 6) + 1) {
            throw new ApiException(HttpStatus.CONFLICT, "Predictions are only available for an upcoming over");
        }
        int cycle = match.getCycle();
        if (!ballRepository.findByMatchIdAndCycleAndInningsAndOverNumber(
                matchId, cycle, request.innings(), request.over()).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Prediction is locked because the over has started");
        }

        var existing = predictionRepository.findByMatchIdAndCycleAndUserIdAndInningsAndOverNumber(
                matchId, cycle, principal.getId(), request.innings(), request.over());
        if (existing.isPresent()) {
            Prediction prediction = existing.get();
            if (prediction.getStatus() != PredictionStatus.PENDING) {
                throw new ApiException(HttpStatus.CONFLICT, "Prediction is locked");
            }
            throw new ApiException(HttpStatus.CONFLICT, "Prediction already submitted");
        }

        Prediction prediction = new Prediction(
                matchId,
                principal.getId(),
                cycle,
                request.innings(),
                request.over(),
                request.bucket()
        );
        return PredictionRecordResponse.from(predictionRepository.save(prediction));
    }

    @Transactional(readOnly = true)
    public List<PredictionRecordResponse> myPredictions(String matchId, UserPrincipal principal) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        return predictionRepository
                .findByMatchIdAndCycleAndUserIdOrderByCreatedAtDesc(matchId, match.getCycle(), principal.getId())
                .stream()
                .map(PredictionRecordResponse::from)
                .toList();
    }

    @Transactional
    public void scoreCompletedOver(String matchId, int innings, int overNumber) {
        int cycle = matchRepository.findById(matchId).map(Match::getCycle).orElse(1);
        scoreCompletedOver(matchId, cycle, innings, overNumber);
    }

    @Transactional
    public void scoreCompletedOver(String matchId, int cycle, int innings, int overNumber) {
        var overBalls = ballRepository.findByMatchIdAndCycleAndInningsAndOverNumber(
                matchId, cycle, innings, overNumber);
        if (overBalls.isEmpty()) return;

        boolean inningsAdvanced = matchRepository.findById(matchId)
                .map(match -> match.getCycle() != cycle || match.getCurrentInnings() != innings
                        || match.getStatus() == MatchStatus.COMPLETED)
                .orElse(false);
        boolean hasCompleteOver = overBalls.stream().filter(Ball::isLegalBall).count() >= 6 || inningsAdvanced;
        if (!hasCompleteOver) return;

        List<Prediction> predictions = predictionRepository
                .findByMatchIdAndCycleAndInningsAndOverNumberAndStatus(
                        matchId, cycle, innings, overNumber, PredictionStatus.PENDING);
        if (predictions.isEmpty()) return;

        int runs = overBalls.stream().mapToInt(ball -> ball.getRuns() + ball.getExtras()).sum();
        PredictionBucket actual = runs <= 5
                ? PredictionBucket.ZERO_TO_FIVE
                : runs <= 10 ? PredictionBucket.SIX_TO_TEN : PredictionBucket.ELEVEN_PLUS;

        for (Prediction p : predictions) {
            int distance = Math.abs(p.getBucket().ordinal() - actual.ordinal());
            p.setPoints(distance == 0 ? 10 : distance == 1 ? 3 : 0);
            p.setStatus(PredictionStatus.SCORED);
        }
    }

    @Transactional
    public void scorePendingOvers(String matchId) {
        predictionRepository.findByMatchIdAndStatus(matchId, PredictionStatus.PENDING).stream()
                .map(p -> new OverKey(p.getCycle(), p.getInnings(), p.getOverNumber()))
                .distinct()
                .forEach(over -> scoreCompletedOver(matchId, over.cycle(), over.innings(), over.overNumber()));
    }

    private record OverKey(int cycle, int innings, int overNumber) {
    }
}
