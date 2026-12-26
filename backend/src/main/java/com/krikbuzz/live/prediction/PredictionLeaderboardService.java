package com.krikbuzz.live.prediction;

import com.krikbuzz.live.leaderboard.LeaderboardEntryResponse;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PredictionLeaderboardService {
    private final PredictionRepository predictionRepository;
    private final UserRepository userRepository;
    private final PredictionService predictionService;

    public PredictionLeaderboardService(
            PredictionRepository predictionRepository,
            UserRepository userRepository,
            PredictionService predictionService
    ) {
        this.predictionRepository = predictionRepository;
        this.userRepository = userRepository;
        this.predictionService = predictionService;
    }

    public List<LeaderboardEntryResponse> leaderboard(String matchId) {
        predictionService.scorePendingOvers(matchId);
        List<Prediction> predictions = predictionRepository.findByMatchId(matchId);
        if (predictions.isEmpty()) {
            return List.of();
        }
        HashMap<UUID, Integer> points = new HashMap<>();
        HashMap<UUID, Integer> correct = new HashMap<>();
        HashMap<UUID, Integer> totals = new HashMap<>();

        for (Prediction prediction : predictions) {
            UUID userId = prediction.getUserId();
            points.merge(userId, prediction.getPoints(), Integer::sum);
            totals.merge(userId, 1, Integer::sum);
            if (prediction.getStatus() == PredictionStatus.SCORED
                    && prediction.getPoints() > 0) {
                correct.merge(userId, 1, Integer::sum);
            }
        }

        Map<UUID, String> namesById = userRepository.findAllById(points.keySet()).stream()
                .collect(Collectors.toMap(User::getId, User::getName, (a, b) -> a));

        List<LeaderboardEntryResponse> entries = new ArrayList<>();
        for (UUID userId : points.keySet()) {
            String name = namesById.getOrDefault(userId, "Unknown Fan");
            entries.add(new LeaderboardEntryResponse(
                    0,
                    userId,
                    name,
                    points.getOrDefault(userId, 0),
                    correct.getOrDefault(userId, 0),
                    totals.getOrDefault(userId, 0)
            ));
        }

        entries.sort(Comparator
                .comparingInt(LeaderboardEntryResponse::points)
                .reversed()
                .thenComparing(LeaderboardEntryResponse::name));
        List<LeaderboardEntryResponse> ranked = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            LeaderboardEntryResponse entry = entries.get(i);
            ranked.add(new LeaderboardEntryResponse(
                    i + 1,
                    entry.userId(),
                    entry.name(),
                    entry.points(),
                    entry.correctPredictions(),
                    entry.totalPredictions()
            ));
        }
        return ranked;
    }
}
