package com.krikbuzz.live.ball;

import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class BallSequenceConstraintTest {

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private BallRepository ballRepository;

    @Test
    void enforcesUniqueSequencePerMatch() {
        matchRepository.saveAndFlush(new Match("constraint-test", "IND vs AUS", MatchStatus.LIVE));

        Ball first = new Ball("constraint-test", 1, 1, 1, 1, 4, 0, ExtraType.NONE, false, null);
        ballRepository.saveAndFlush(first);

        Ball duplicate = new Ball("constraint-test", 1, 1, 1, 2, 1, 0, ExtraType.NONE, false, null);
        assertThatThrownBy(() -> ballRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
