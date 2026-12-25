package com.krikbuzz.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class GeminiModerationService {

    private static final List<String> BLOCKED_KEYWORDS = List.of(
        "idiot", "stupid", "hate", "kill", "abuse", "trash", "dumb"
    );

    private final String apiKey;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .build();

    public GeminiModerationService(@Value("${gemini.api.key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    public boolean isAbusive(String text) {
        String lower = text.toLowerCase();
        for (String word : BLOCKED_KEYWORDS) {
            if (lower.matches(".*\\b" + word + "\\b.*")) {
                return true;
            }
        }

        if (apiKey == null || apiKey.isBlank()) {
            return false;
        }

        try {
            String prompt = "You are a strict live cricket chat moderator. "
                + "Reply with ONLY 'FLAG' if the message contains hate speech, harassment, threats, "
                + "or severe profanity. Otherwise reply with ONLY 'OK'. Message: " + text;

            Map<String, Object> body = Map.of(
                "contents", List.of(
                    Map.of("parts", List.of(Map.of("text", prompt)))
                )
            );

            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + apiKey;

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Gemini moderation returned status {}", response.statusCode());
                return false;
            }

            JsonNode root = objectMapper.readTree(response.body());
            String verdict = root.path("candidates").path(0)
                .path("content").path("parts").path(0)
                .path("text").asText("").trim().toUpperCase();

            return verdict.contains("FLAG");
        } catch (Exception e) {
            log.warn("Gemini moderation failed, allowing message: {}", e.getMessage());
            return false;
        }
    }
}