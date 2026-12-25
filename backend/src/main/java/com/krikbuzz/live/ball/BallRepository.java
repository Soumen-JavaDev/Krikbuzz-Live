package com.krikbuzz.live.ball;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BallRepository extends JpaRepository<Ball, UUID> {

    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int sinceSeq);

    List<Ball> findByMatchIdAndInningsAndOverNumber(String matchId, int innings, int overNumber);

    List<Ball> findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
            String matchId,
            int sinceSeq,
            int throughSeq
    );

    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);

    List<Ball> findTop12ByMatchIdOrderBySeqDesc(String matchId);

    Optional<Ball> findByMatchIdAndSeq(String matchId, int seq);
}
