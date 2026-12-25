package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Ball;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<Ball, Long> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, Integer seq);
    List<Ball> findByMatchIdOrderBySeqAsc(String matchId);
    List<Ball> findByMatchIdAndInningsAndOverNumber(String matchId, Integer innings, Integer overNumber);
    void deleteByMatchId(String matchId);
}