package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AskMatchServiceTest {

    private final MatchRepository matchRepository = mock(MatchRepository.class);
    private final BallRepository ballRepository = mock(BallRepository.class);
    private final GeminiClient geminiClient = mock(GeminiClient.class);
    private final AskMatchService askMatchService =
            new AskMatchService(matchRepository, ballRepository, geminiClient);

    @Test
    void groundsAnswerPromptInPersistedMatchAndRecentDeliveries() {
        Match match = new Match("match-1", "Falcons vs Tigers", MatchStatus.LIVE);
        match.setTotalRuns(42);
        match.setTotalWickets(2);
        match.setLegalBalls(18);
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(ballRepository.findTop12ByMatchIdOrderBySeqDesc("match-1")).thenReturn(List.of(
                new Ball("match-1", 18, 1, 3, 6, 4, 0, ExtraType.NONE, false, null)
        ));
        when(ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc("match-1", 1, 1)).thenReturn(List.of(
                new Ball("match-1", 18, 1, 3, 6, 4, 0, ExtraType.NONE, false, null)
        ));
        when(geminiClient.generateText(anyString(), anyString(), eq(220))).thenReturn("42 for 2.");

        AskMatchResponse response = askMatchService.ask("match-1", new AskMatchRequest("What is the score?"));

        assertThat(response.answer()).isEqualTo("42 for 2.");
        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(geminiClient).generateText(anyString(), prompt.capture(), eq(220));
        assertThat(prompt.getValue())
                .contains("Falcons vs Tigers")
                .contains("42/2 after 18 legal balls")
                .contains("3.6: 4 total runs")
                .contains("What is the score?");
    }

    @Test
    void rejectsUnknownMatchesBeforeCallingGemini() {
        when(matchRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> askMatchService.ask("missing", new AskMatchRequest("Who is batting?")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Match not found");
    }

    @Test
    void refusesTopScorerQuestionsWhenNoBatterStatisticsAreStored() {
        when(matchRepository.findById("match-1"))
                .thenReturn(Optional.of(new Match("match-1", "Falcons vs Tigers", MatchStatus.LIVE)));

        AskMatchResponse response = askMatchService.ask(
                "match-1",
                new AskMatchRequest("Who is the top scorer?")
        );

        assertThat(response.answer()).contains("batter and bowler statistics aren't recorded");
        org.mockito.Mockito.verifyNoInteractions(geminiClient);
    }

    @Test
    void answersTopScorerFromStoredBatterDataWhenGeminiIsUnavailable() {
        Match match = new Match("match-1", "India vs Australia", MatchStatus.LIVE);
        match.setTotalRuns(16);
        match.setLegalBalls(3);
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        List<Ball> balls = List.of(
                new Ball("match-1", 1, 1, 1, 1, 1, 4, 0, ExtraType.NONE, false, null, "Rohit Sharma", "Mitchell Starc"),
                new Ball("match-1", 2, 1, 1, 1, 2, 6, 0, ExtraType.NONE, false, null, "Virat Kohli", "Mitchell Starc"),
                new Ball("match-1", 3, 1, 1, 1, 3, 6, 0, ExtraType.NONE, false, null, "Virat Kohli", "Mitchell Starc")
        );
        when(ballRepository.findTop12ByMatchIdOrderBySeqDesc("match-1")).thenReturn(balls);
        when(ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc("match-1", 1, 1)).thenReturn(balls);
        when(geminiClient.generateText(anyString(), anyString(), eq(220)))
                .thenThrow(new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "AI service is not configured"));

        AskMatchResponse response = askMatchService.ask("match-1", new AskMatchRequest("Who is the top scorer?"));

        assertThat(response.answer()).contains("Virat Kohli").contains("12 runs");
    }

    @Test
    void refusesUnsupportedExternalTopicsWithoutCallingGemini() {
        when(matchRepository.findById("match-1"))
                .thenReturn(Optional.of(new Match("match-1", "India vs Australia", MatchStatus.LIVE)));

        AskMatchResponse response = askMatchService.ask("match-1", new AskMatchRequest("What is the weather at the stadium?"));

        assertThat(response.answer()).isEqualTo("I can't answer that from the stored match data.");
        org.mockito.Mockito.verifyNoInteractions(geminiClient);
    }

    @Test
    void refusesAnAnswerContainingNumbersAbsentFromTheStoredMatchSnapshot() {
        Match match = new Match("match-1", "Falcons vs Tigers", MatchStatus.LIVE);
        match.setTotalRuns(42);
        match.setTotalWickets(2);
        match.setLegalBalls(18);
        when(matchRepository.findById("match-1")).thenReturn(Optional.of(match));
        when(ballRepository.findTop12ByMatchIdOrderBySeqDesc("match-1")).thenReturn(List.of());
        when(geminiClient.generateText(anyString(), anyString(), eq(220)))
                .thenReturn("The score is 42 for 2 after 18 balls, with 99 sixes.");

        AskMatchResponse response = askMatchService.ask("match-1", new AskMatchRequest("Summarize the score."));

        assertThat(response.answer()).isEqualTo("I can't answer that from the stored match data.");
    }
}
