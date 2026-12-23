package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.BallSimulatorService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final BallSimulatorService ballSimulatorService;

    @GetMapping
    public List<Map<String,Object>> getMatches() {
        return matchRepository.findAll().stream()
            .map(this::toMatchResponse)
            .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getMatch(@PathVariable String id) {
        return matchRepository.findById(id)
            .map(match -> ResponseEntity.ok(toMatchResponse(match)))
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/balls")
    public Map<String, List<Ball>> getBalls(
        @PathVariable String id,
        @RequestParam(defaultValue = "0") int since
    ) {
        List<Ball> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(id, since);
        return Map.of("balls", balls);
    }

    @PostMapping("/{id}/simulate")
    public ResponseEntity<Ball> simulateBall(@PathVariable String id) {
        Ball ball = ballSimulatorService.simulateNextBall(id);
        return ResponseEntity.ok(ball);
    }

    private Map<String, Object> toMatchResponse(Match match) {
        int completedOvers = match.getLegalBalls() / 6;
        int remainingBalls = match.getLegalBalls() % 6;
        String oversFormatted = completedOvers + "." + remainingBalls;
        double runRate = match.getLegalBalls() == 0
            ? 0.0
            : Math.round(((match.getTotalRuns() * 6.0) / match.getLegalBalls()) * 100.0) / 100.0;

        return Map.ofEntries(
            Map.entry("id", match.getId()),
            Map.entry("title", match.getTitle()),
            Map.entry("teamA", match.getTeamA()),
            Map.entry("teamB", match.getTeamB()),
            Map.entry("status", match.getStatus()),
            Map.entry("currentInnings", match.getCurrentInnings()),
            Map.entry("totalRuns", match.getTotalRuns()),
            Map.entry("wickets", match.getWickets()),
            Map.entry("legalBalls", match.getLegalBalls()),
            Map.entry("overs", oversFormatted),
            Map.entry("runRate", runRate),
            Map.entry("lastSeq", match.getLastSeq()),
            Map.entry("updatedAt", match.getUpdatedAt())
        );
    }
}