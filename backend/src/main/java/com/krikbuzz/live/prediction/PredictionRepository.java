package com.krikbuzz.live.prediction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    Optional<Prediction> findByMatchIdAndCycleAndUserIdAndInningsAndOverNumber(
            String matchId, int cycle, UUID userId, int innings, int overNumber);

    Optional<Prediction> findByMatchIdAndUserIdAndInningsAndOverNumber(
            String matchId, UUID userId, int innings, int overNumber);

    List<Prediction> findByMatchId(String matchId);

    List<Prediction> findByMatchIdAndCycleAndUserIdOrderByCreatedAtDesc(String matchId, int cycle, UUID userId);

    List<Prediction> findByMatchIdAndStatus(String matchId, PredictionStatus status);

    List<Prediction> findByMatchIdAndCycleAndInningsAndOverNumberAndStatus(
            String matchId, int cycle, int innings, int overNumber, PredictionStatus status);
}
