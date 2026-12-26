package com.krikbuzz.live.ai;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InningsSummaryRepository extends JpaRepository<InningsSummaryEntity, UUID> {
    List<InningsSummaryEntity> findTop6ByMatchIdOrderByCreatedAtDesc(String matchId);

    Optional<InningsSummaryEntity> findByMatchIdAndCycleAndInnings(String matchId, int cycle, int innings);
}
