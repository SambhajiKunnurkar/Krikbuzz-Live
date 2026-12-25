package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.service.PredictionScoringService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches/{id}/leaderboard")
@RequiredArgsConstructor
public class LeaderboardController {

    private final PredictionScoringService scoringService;

    @GetMapping
    public Map<String, List<Map<String, Object>>> getLeaderboard(@PathVariable String id) {
    return Map.of("leaderboard", scoringService.getLeaderboard(id));
}
}