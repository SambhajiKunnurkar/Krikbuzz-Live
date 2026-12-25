package com.krikbuzz.backend.service;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.websocket.MatchWebSocketHandler;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PredictionScoringService {

    private static final List<String> BUCKET_ORDER = List.of("0-5", "6-10", "11+");

    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;
    private final UserRepository userRepository;
    private final MatchWebSocketHandler webSocketHandler;

    @Transactional
    public void scoreOver(String matchId, int innings, int overNumber) {
        List<Prediction> pending = predictionRepository
            .findByMatchIdAndInningsAndOverNumberAndScoredFalse(matchId, innings, overNumber);

        if (pending.isEmpty()) {
            return;
        }

        List<Ball> overBalls = ballRepository
            .findByMatchIdAndInningsAndOverNumber(matchId, innings, overNumber);

        int overRuns = overBalls.stream()
            .mapToInt(b -> b.getRunsScored() + b.getExtras())
            .sum();

        String actualBucket = toBucket(overRuns);
        int actualIdx = BUCKET_ORDER.indexOf(actualBucket);

        for (Prediction prediction : pending) {
            int predIdx = BUCKET_ORDER.indexOf(prediction.getBucket());
            int diff = Math.abs(actualIdx - predIdx);
            int points = 0;
            if (diff == 0) {
                points = 10;
            } else if (diff == 1) {
                points = 3;
            }

            prediction.setPointsAwarded(points);
            prediction.setScored(true);
            predictionRepository.save(prediction);
        }

List<Map<String, Object>> leaderboard = getLeaderboard(matchId);        webSocketHandler.broadcastJson(matchId, Map.of(
            "type", "leaderboard_update",
            "matchId", matchId,
            "over", overNumber,
            "actualRuns", overRuns,
            "actualBucket", actualBucket,
            "leaderboard", leaderboard
        ));

        log.info("Scored {} predictions for match {} over {} ({} runs, bucket {})",
            pending.size(), matchId, overNumber, overRuns, actualBucket);
    }

public List<Map<String, Object>> getLeaderboard(String matchId) {        List<Prediction> predictions = predictionRepository.findByMatchId(matchId);
        Map<Long, Integer> totals = new HashMap<>();

        for (Prediction prediction : predictions) {
            if (Boolean.TRUE.equals(prediction.getScored())) {
                int pts = prediction.getPointsAwarded() == null ? 0 : prediction.getPointsAwarded();
                totals.merge(prediction.getUserId(), pts, Integer::sum);
            }
        }

List<Map<String, Object>> entries = new ArrayList<>();        for (Map.Entry<Long, Integer> entry : totals.entrySet()) {
            User user = userRepository.findById(entry.getKey()).orElse(null);
            String name = user != null ? user.getName() : "Fan #" + entry.getKey();
            Map<String, Object> row = new HashMap<>();
            row.put("userId", entry.getKey());
            row.put("name", name);
            row.put("points", entry.getValue());
            entries.add(row);
        }

        entries.sort(Comparator.comparingInt((Map<String, Object> m) -> (Integer) m.get("points")).reversed());
        return entries;
    }

    private String toBucket(int runs) {
        if (runs <= 5) {
            return "0-5";
        }
        if (runs <= 10) {
            return "6-10";
        }
        return "11+";
    }
}