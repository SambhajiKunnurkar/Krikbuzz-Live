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
        .connectTimeout(Duration.ofSeconds(4))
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
                .timeout(Duration.ofSeconds(6))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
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
        if (Boolean.TRUE.equals(ball.getWicket())) {
            return String.format("OUT! %s removes %s (%s)!", ball.getBowler(), ball.getBatter(), ball.getWicketType());
        }
        if (!Boolean.TRUE.equals(ball.getLegal())) {
            return String.format("%s strays off line — %s called.", ball.getBowler(), ball.getExtraType());
        }
        return switch (ball.getRunsScored()) {
            case 0 -> String.format("Dot ball from %s, %s defends solidly.", ball.getBowler(), ball.getBatter());
            case 4 -> String.format("FOUR! %s cracks %s through the gap.", ball.getBatter(), ball.getBowler());
            case 6 -> String.format("SIX! %s launches %s deep into the stands!", ball.getBatter(), ball.getBowler());
            default -> String.format("%s pushes %s for %d run(s).", ball.getBatter(), ball.getBowler(), ball.getRunsScored());
        };
    }
}