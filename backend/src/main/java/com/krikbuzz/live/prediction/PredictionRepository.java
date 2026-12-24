package com.krikbuzz.live.prediction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    Optional<Prediction> findByMatchIdAndUserIdAndInningsAndOverNumber(
            String matchId, UUID userId, int innings, int overNumber);
    List<Prediction> findByMatchId(String matchId);
    List<Prediction> findByMatchIdAndStatus(String matchId, PredictionStatus status);
}
