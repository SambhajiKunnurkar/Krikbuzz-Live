package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Prediction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    boolean existsByMatchIdAndUserIdAndInningsAndOverNumber(
        String matchId,
        Long userId,
        Integer innings,
        Integer overNumber
    );

    List<Prediction> findByMatchIdAndInningsAndOverNumberAndScoredFalse(
        String matchId,
        Integer innings,
        Integer overNumber
    );

    List<Prediction> findByMatchId(String matchId);
}