package com.krikbuzz.live.prediction;

import com.krikbuzz.live.leaderboard.LeaderboardEntryResponse;
import com.krikbuzz.live.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class PredictionController {
    private final PredictionService predictionService;
    private final PredictionLeaderboardService leaderboardService;

    public PredictionController(
            PredictionService predictionService,
            PredictionLeaderboardService leaderboardService
    ) {
        this.predictionService = predictionService;
        this.leaderboardService = leaderboardService;
    }

    @PostMapping("/{id}/predictions")
    public PredictionRecordResponse submit(
            @PathVariable String id,
            @Valid @RequestBody PredictionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return predictionService.submit(id, request, principal);
    }

    @GetMapping("/{id}/predictions")
    public List<PredictionRecordResponse> myPredictions(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return predictionService.myPredictions(id, principal);
    }

    @GetMapping("/{id}/leaderboard")
    public List<LeaderboardEntryResponse> leaderboard(@PathVariable String id) {
        return leaderboardService.leaderboard(id);
    }
}
