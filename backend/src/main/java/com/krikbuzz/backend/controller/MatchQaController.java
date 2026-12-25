package com.krikbuzz.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/matches/{id}/qa")
@RequiredArgsConstructor
public class MatchQaController {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;

    @Value("${gemini.api.key:}")
    private String apiKey;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .build();

    public record QaRequest(
        @NotBlank @Size(max = 300) String question
    ) {}

    @PostMapping
    public ResponseEntity<?> askMatchQuestion(
        @PathVariable String id,
        @Valid @RequestBody QaRequest req
    ) {
        Match match = matchRepository.findById(id).orElse(null);
        if (match == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Match not found"));
        }

        List<Ball> balls = ballRepository.findByMatchIdOrderBySeqAsc(id);
        String facts = buildGroundedFacts(match, balls);
        String answer = generateAnswer(req.question().trim(), facts);

        return ResponseEntity.ok(Map.of(
            "matchId", id,
            "question", req.question().trim(),
            "answer", answer
        ));
    }

    private String buildGroundedFacts(Match match, List<Ball> balls) {
        int completedOvers = match.getLegalBalls() / 6;
        int remainingBalls = match.getLegalBalls() % 6;
        double runRate = match.getLegalBalls() == 0
            ? 0.0
            : Math.round(((match.getTotalRuns() * 6.0) / match.getLegalBalls()) * 100.0) / 100.0;

        int fours = 0;
        int sixes = 0;
        int extras = 0;
        Map<String, Integer> batterRuns = new HashMap<>();
        Map<String, Integer> bowlerWickets = new HashMap<>();

        for (Ball b : balls) {
            if (b.getRunsScored() == 4) {
                fours++;
            } else if (b.getRunsScored() == 6) {
                sixes++;
            }
            extras += b.getExtras();
            batterRuns.merge(b.getBatter(), b.getRunsScored(), Integer::sum);
            if (Boolean.TRUE.equals(b.getWicket())) {
                bowlerWickets.merge(b.getBowler(), 1, Integer::sum);
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Match: %s (%s vs %s), Status: %s%n",
            match.getTitle(), match.getTeamA(), match.getTeamB(), match.getStatus()));
        sb.append(String.format("Score: %d/%d in %d.%d overs (Run rate: %.2f)%n",
            match.getTotalRuns(), match.getWickets(), completedOvers, remainingBalls, runRate));
        sb.append(String.format("Boundaries: %d fours, %d sixes | Extras: %d%n",
            fours, sixes, extras));
        sb.append("Batter runs: ").append(batterRuns).append("\n");
        sb.append("Bowler wickets: ").append(bowlerWickets).append("\n");

        return sb.toString();
    }

    private String generateAnswer(String question, String facts) {
        if (apiKey == null || apiKey.isBlank()) {
            return "Based on live match stats:\n" + facts;
        }

        try {
            String prompt = "You are Krikbuzz Live's AI match analyst. "
                + "Answer the user's question in 1-2 crisp sentences using ONLY the verified database facts below. "
                + "Do not invent any numbers or events.\n\n"
                + "FACTS:\n" + facts + "\n"
                + "QUESTION: " + question;

            Map<String, Object> body = Map.of(
                "contents", List.of(
                    Map.of("parts", List.of(Map.of("text", prompt)))
                )
            );

            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + apiKey;

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(6))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return "Based on live match stats:\n" + facts;
            }

            JsonNode root = objectMapper.readTree(response.body());
            String text = root.path("candidates").path(0)
                .path("content").path("parts").path(0)
                .path("text").asText("").trim();

            return text.isBlank() ? "Based on live match stats:\n" + facts : text;
        } catch (Exception e) {
            log.warn("Gemini Q&A fallback: {}", e.getMessage());
            return "Based on live match stats:\n" + facts;
        }
    }
}