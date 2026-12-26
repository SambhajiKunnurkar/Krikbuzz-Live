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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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
        .connectTimeout(Duration.ofSeconds(8))
        .build();

    private static final Map<String, String> PLAYER_ALIASES = Map.ofEntries(
        Map.entry("virat", "V. Kohli"),
        Map.entry("kohli", "V. Kohli"),
        Map.entry("rohit", "R. Sharma"),
        Map.entry("sharma", "R. Sharma"),
        Map.entry("shubman", "S. Gill"),
        Map.entry("gill", "S. Gill"),
        Map.entry("shreyas", "S. Iyer"),
        Map.entry("iyer", "S. Iyer"),
        Map.entry("rahul", "K.L. Rahul"),
        Map.entry("kl", "K.L. Rahul"),
        Map.entry("hardik", "H. Pandya"),
        Map.entry("pandya", "H. Pandya"),
        Map.entry("jadeja", "R. Jadeja"),
        Map.entry("pant", "R. Pant"),
        Map.entry("axar", "A. Patel"),
        Map.entry("patel", "A. Patel"),
        Map.entry("bumrah", "J. Bumrah"),
        Map.entry("siraj", "M. Siraj"),
        Map.entry("starc", "M. Starc"),
        Map.entry("cummins", "P. Cummins"),
        Map.entry("hazlewood", "J. Hazlewood"),
        Map.entry("zampa", "A. Zampa"),
        Map.entry("maxwell", "G. Maxwell")
    );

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

        String question = req.question().trim();
        List<Ball> balls = ballRepository.findByMatchIdOrderBySeqAsc(id);

        int completedOvers = match.getLegalBalls() / 6;
        int remainingBalls = match.getLegalBalls() % 6;
        String overs = completedOvers + "." + remainingBalls;
        double runRate = match.getLegalBalls() == 0
            ? 0.0
            : Math.round(((match.getTotalRuns() * 6.0) / match.getLegalBalls()) * 100.0) / 100.0;

        int fours = 0;
        int sixes = 0;
        int extras = 0;
        Map<String, Integer> batterRuns = new HashMap<>();
        Map<String, Integer> batterBalls = new HashMap<>();
        Map<String, Integer> batterFours = new HashMap<>();
        Map<String, Integer> batterSixes = new HashMap<>();
        Map<String, Integer> bowlerWickets = new HashMap<>();
        Map<String, Integer> bowlerRuns = new HashMap<>();
        Map<String, Integer> bowlerBalls = new HashMap<>();

        for (Ball b : balls) {
            int r = b.getRunsScored() == null ? 0 : b.getRunsScored();
            int ex = b.getExtras() == null ? 0 : b.getExtras();
            boolean legal = Boolean.TRUE.equals(b.getLegal());

            if (r == 4) fours++;
            else if (r == 6) sixes++;
            extras += ex;

            if (b.getBatter() != null) {
                batterRuns.merge(b.getBatter(), r, Integer::sum);
                if (legal) batterBalls.merge(b.getBatter(), 1, Integer::sum);
                if (r == 4) batterFours.merge(b.getBatter(), 1, Integer::sum);
                if (r == 6) batterSixes.merge(b.getBatter(), 1, Integer::sum);
            }

            if (b.getBowler() != null) {
                bowlerRuns.merge(b.getBowler(), r + ex, Integer::sum);
                if (legal) bowlerBalls.merge(b.getBowler(), 1, Integer::sum);
                if (Boolean.TRUE.equals(b.getWicket())) {
                    bowlerWickets.merge(b.getBowler(), 1, Integer::sum);
                }
            }
        }

        String facts = String.format(
            "Match: %s (%s vs %s), Status: %s%n"
            + "Score: %d/%d in %s overs (Run rate: %.2f)%n"
            + "Boundaries: %d fours, %d sixes | Extras: %d%n"
            + "Batter runs: %s%n"
            + "Bowler wickets: %s%n",
            match.getTitle(), match.getTeamA(), match.getTeamB(), match.getStatus(),
            match.getTotalRuns(), match.getWickets(), overs, runRate,
            fours, sixes, extras, batterRuns, bowlerWickets
        );

        String fallback = buildSmartFallback(
            question, match, overs, runRate, fours, sixes, extras,
            batterRuns, batterBalls, batterFours, batterSixes,
            bowlerWickets, bowlerRuns, bowlerBalls
        );

        String answer = generateAnswer(question, facts, fallback);

        return ResponseEntity.ok(Map.of(
            "matchId", id,
            "question", question,
            "answer", answer
        ));
    }

    private String generateAnswer(String question, String facts, String fallback) {
        if (apiKey == null || apiKey.isBlank()) {
            return fallback;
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
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Gemini Q&A returned HTTP {}: {}", response.statusCode(), response.body());
                return fallback;
            }

            JsonNode root = objectMapper.readTree(response.body());
            String text = root.path("candidates").path(0)
                .path("content").path("parts").path(0)
                .path("text").asText("").trim();

            return text.isBlank() ? fallback : text;
        } catch (Exception e) {
            log.warn("Gemini Q&A fallback: {}", e.getMessage());
            return fallback;
        }
    }

    private String buildSmartFallback(
        String question,
        Match match,
        String overs,
        double runRate,
        int fours,
        int sixes,
        int extras,
        Map<String, Integer> batterRuns,
        Map<String, Integer> batterBalls,
        Map<String, Integer> batterFours,
        Map<String, Integer> batterSixes,
        Map<String, Integer> bowlerWickets,
        Map<String, Integer> bowlerRuns,
        Map<String, Integer> bowlerBalls
    ) {
        String q = question == null ? "" : question.toLowerCase(Locale.ROOT);

        for (Map.Entry<String, String> entry : PLAYER_ALIASES.entrySet()) {
            if (q.contains(entry.getKey())) {
                String player = entry.getValue();
                if (batterRuns.containsKey(player)) {
                    int r = batterRuns.getOrDefault(player, 0);
                    int b = batterBalls.getOrDefault(player, 0);
                    int f4 = batterFours.getOrDefault(player, 0);
                    int f6 = batterSixes.getOrDefault(player, 0);
                    double sr = b > 0 ? (r * 100.0) / b : 0.0;
                    return String.format("%s has scored %d runs off %d balls (SR %.1f, %d fours, %d sixes).", player, r, b, sr, f4, f6);
                }
                if (bowlerRuns.containsKey(player)) {
                    int w = bowlerWickets.getOrDefault(player, 0);
                    int rc = bowlerRuns.getOrDefault(player, 0);
                    int bb = bowlerBalls.getOrDefault(player, 0);
                    String ov = (bb / 6) + "." + (bb % 6);
                    return String.format("%s has figures of %d-%d in %s overs.", player, w, rc, ov);
                }
                return player + " hasn't played a ball yet in this match.";
            }
        }

        if (q.contains("most runs") || q.contains("top scorer") || q.contains("highest") || q.contains("leading")) {
            return batterRuns.entrySet().stream()
                .max(Comparator.comparingInt(Map.Entry::getValue))
                .map(e -> {
                    int b = batterBalls.getOrDefault(e.getKey(), 0);
                    return String.format("%s is the top scorer with %d runs off %d balls.", e.getKey(), e.getValue(), b);
                })
                .orElse("No runs have been scored yet.");
        }

        if (q.contains("most wickets") || q.contains("best bowler") || q.contains("wicket")) {
            return bowlerWickets.entrySet().stream()
                .max(Comparator.comparingInt(Map.Entry::getValue))
                .map(e -> String.format("%s leads the bowling with %d wicket(s) (total wickets fallen: %d).", e.getKey(), e.getValue(), match.getWickets()))
                .orElse(String.format("%d wicket(s) have fallen so far.", match.getWickets()));
        }

        if (q.contains("four") || q.contains("six") || q.contains("boundar") || q.contains("4s") || q.contains("6s")) {
            return String.format("There have been %d fours and %d sixes hit so far (%d total boundaries).", fours, sixes, fours + sixes);
        }

        if (q.contains("extra") || q.contains("wide") || q.contains("no ball")) {
            return String.format("There have been %d extra run(s) conceded so far.", extras);
        }

        return String.format(
            "%s are %d/%d in %s overs at a run rate of %.2f.",
            match.getTeamA(), match.getTotalRuns(), match.getWickets(), overs, runRate
        );
    }
}