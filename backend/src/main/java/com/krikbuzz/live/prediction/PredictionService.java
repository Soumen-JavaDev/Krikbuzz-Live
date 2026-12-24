package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        }
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Prediction request is required");
        }

        var existing = predictionRepository.findByMatchIdAndUserIdAndInningsAndOverNumber(
                matchId, principal.getId(), request.innings(), request.over());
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
                request.innings(),
                request.over(),
                request.bucket()
        );
        return PredictionRecordResponse.from(predictionRepository.save(prediction));
    }

    @Transactional
    public void scoreCompletedOver(String matchId, int innings, int overNumber) {
        var predictions = predictionRepository.findByMatchIdAndStatus(matchId, PredictionStatus.PENDING);
        var overBalls = ballRepository.findByMatchIdAndInningsAndOverNumber(matchId, innings, overNumber);
        if (overBalls.isEmpty()) return;

        boolean hasCompleteOver = overBalls.stream().filter(Ball::isLegalBall).count() >= 6;
        if (!hasCompleteOver) return;

        int runs = overBalls.stream().mapToInt(ball -> ball.getRuns() + ball.getExtras()).sum();
        PredictionBucket actual = runs <= 5
                ? PredictionBucket.ZERO_TO_FIVE
                : runs <= 10 ? PredictionBucket.SIX_TO_TEN : PredictionBucket.ELEVEN_PLUS;

        predictions.stream()
                .filter(p -> p.getInnings() == innings && p.getOverNumber() == overNumber)
                .forEach(p -> {
                    if (p.getBucket() == actual) {
                        p.setPoints(10);
                    }
                    p.setStatus(PredictionStatus.SCORED);
                });
    }

    @Transactional
    public void scorePendingOvers(String matchId) {
        predictionRepository.findByMatchIdAndStatus(matchId, PredictionStatus.PENDING).stream()
                .map(prediction -> new OverKey(prediction.getInnings(), prediction.getOverNumber()))
                .distinct()
                .forEach(over -> scoreCompletedOver(matchId, over.innings(), over.overNumber()));
    }

    private record OverKey(int innings, int overNumber) {
    }
}
