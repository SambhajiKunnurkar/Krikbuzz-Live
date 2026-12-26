package com.krikbuzz.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.websocket.MatchWebSocketHandler;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class GeminiCommentaryService {

    private final BallRepository ballRepository;
    private final MatchWebSocketHandler webSocketHandler;
    private final String apiKey;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .build();

    public GeminiCommentaryService(
        BallRepository ballRepository,
        MatchWebSocketHandler webSocketHandler,
        @Value("${gemini.api.key:}") String apiKey
    ) {
        this.ballRepository = ballRepository;
        this.webSocketHandler = webSocketHandler;
        this.apiKey = apiKey;
    }

    @Async
    public void generateAndBroadcast(Ball ball) {
        String commentary = generateCommentary(ball);

        ball.setCommentary(commentary);
        ballRepository.save(ball);

        webSocketHandler.broadcastJson(ball.getMatchId(), Map.of(
            "type", "commentary",
            "matchId", ball.getMatchId(),
            "seq", ball.getSeq(),
            "text", commentary
        ));
    }

    private String generateCommentary(Ball ball) {
        if (apiKey == null || apiKey.isBlank()) {
            return buildFallback(ball);
        }

        try {
            String event = Boolean.TRUE.equals(ball.getWicket())
                ? "WICKET (" + ball.getWicketType() + ")"
                : (!Boolean.TRUE.equals(ball.getLegal())
                    ? ball.getExtraType() + " (+" + ball.getExtras() + ")"
                    : ball.getRunsScored() + " runs");

            String prompt = String.format(
                "Write one energetic cricket commentary sentence (max 18 words) for over %d.%d: %s bowling to %s, result: %s. Do not use quotes.",
                ball.getOverNumber(), ball.getBallInOver(), ball.getBowler(), ball.getBatter(), event
            );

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
                log.warn("Gemini commentary returned HTTP {} for seq={}: {}",
                    response.statusCode(), ball.getSeq(), response.body());
                return buildFallback(ball);
            }

            JsonNode root = objectMapper.readTree(response.body());
            String text = root.path("candidates").path(0)
                .path("content").path("parts").path(0)
                .path("text").asText("").trim();

            return text.isBlank() ? buildFallback(ball) : text;
        } catch (Exception e) {
            log.warn("Gemini commentary fallback for seq={}: {}", ball.getSeq(), e.getMessage());
            return buildFallback(ball);
        }
    }

    private String buildFallback(Ball ball) {
        String batter = ball.getBatter();
        String bowler = ball.getBowler();
        int idx = Math.abs(ball.getSeq());

        if (Boolean.TRUE.equals(ball.getWicket())) {
            List<String> lines = List.of(
                String.format("OUT! %s strikes and sends %s packing (%s)!", bowler, batter, ball.getWicketType()),
                String.format("Huge breakthrough! %s gets the better of %s — %s!", bowler, batter, ball.getWicketType()),
                String.format("Gone! %s walks back after a sharp %s dismissal off %s.", batter, ball.getWicketType(), bowler),
                String.format("The crowd erupts as %s dismisses %s (%s)!", bowler, batter, ball.getWicketType())
            );
            return lines.get(idx % lines.size());
        }

        if (!Boolean.TRUE.equals(ball.getLegal())) {
            List<String> lines = List.of(
                String.format("%s loses line and length — %s signaled by the umpire.", bowler, ball.getExtraType()),
                String.format("Bonus run! %s bowls a %s, extra delivery coming up.", bowler, ball.getExtraType()),
                String.format("Umpire stretches the arms — %s off %s.", ball.getExtraType(), bowler),
                String.format("Wayward from %s, called %s.", bowler, ball.getExtraType())
            );
            return lines.get(idx % lines.size());
        }

        return switch (ball.getRunsScored()) {
            case 0 -> {
                List<String> lines = List.of(
                    String.format("Dot ball from %s, %s defends with soft hands.", bowler, batter),
                    String.format("Tight line by %s, no room for %s to score.", bowler, batter),
                    String.format("%s plays it straight back to %s — no run.", batter, bowler),
                    String.format("Good carry, beaten outside off! %s keeps %s quiet.", bowler, batter),
                    String.format("Solid forward press from %s, finds the fielder at cover.", batter)
                );
                yield lines.get(idx % lines.size());
            }
            case 1 -> {
                List<String> lines = List.of(
                    String.format("%s nudges %s into the gap for a quick single.", batter, bowler),
                    String.format("Easy rotation of strike as %s pushes %s to long-on.", batter, bowler),
                    String.format("Smart cricket from %s, tucks it square for one.", batter),
                    String.format("%s works %s off the pads for a single.", batter, bowler)
                );
                yield lines.get(idx % lines.size());
            }
            case 2 -> {
                List<String> lines = List.of(
                    String.format("Great running! %s threads %s past point for a couple.", batter, bowler),
                    String.format("%s pierces the infield and sprints back for two.", batter),
                    String.format("Driven firmly into the deep off %s — they'll take two.", bowler),
                    String.format("Good placement by %s, hustles back for the second run.", batter)
                );
                yield lines.get(idx % lines.size());
            }
            case 4 -> {
                List<String> lines = List.of(
                    String.format("FOUR! %s cracks %s screaming through the covers.", batter, bowler),
                    String.format("Crisp timing! %s finds the boundary ropes off %s.", batter, bowler),
                    String.format("Shot! %s punishes %s with a textbook drive for four.", batter, bowler),
                    String.format("Raced away to the fence! Classy boundary from %s.", batter)
                );
                yield lines.get(idx % lines.size());
            }
            case 6 -> {
                List<String> lines = List.of(
                    String.format("SIX! %s launches %s deep into the second tier!", batter, bowler),
                    String.format("Massive hit! %s clears the ropes comfortably off %s.", batter, bowler),
                    String.format("That's gone miles! %s deposits %s into the stands!", batter, bowler),
                    String.format("Pure power from %s — dispatched over long-on for six!", batter)
                );
                yield lines.get(idx % lines.size());
            }
            default -> String.format("%s takes %d run(s) off %s.", batter, ball.getRunsScored(), bowler);
        };
    }
}