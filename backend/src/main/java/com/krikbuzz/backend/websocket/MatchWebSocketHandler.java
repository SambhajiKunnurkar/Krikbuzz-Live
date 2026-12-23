package com.krikbuzz.backend.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.backend.model.Ball;
import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Slf4j
@Component
@RequiredArgsConstructor
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Set<WebSocketSession>> matchSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String matchId = getQueryParam(session.getUri(), "matchId", "demo");
        session.getAttributes().put("matchId", matchId);

        matchSessions
            .computeIfAbsent(matchId, k -> ConcurrentHashMap.newKeySet())
            .add(session);

        log.info("WS connected: sessionId={} matchId={} active={}",
            session.getId(), matchId, matchSessions.get(matchId).size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String matchId = (String) session.getAttributes().get("matchId");
        if (matchId != null) {
            Set<WebSocketSession> sessions = matchSessions.get(matchId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    matchSessions.remove(matchId);
                }
            }
        }
        log.info("WS closed: sessionId={} matchId={}", session.getId(), matchId);
    }

    public void broadcastBall(Ball ball) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "ball");
        payload.put("seq", ball.getSeq());
        payload.put("matchId", ball.getMatchId());
        payload.put("innings", ball.getInnings());
        payload.put("overNumber", ball.getOverNumber());
        payload.put("ballInOver", ball.getBallInOver());
        payload.put("batter", ball.getBatter());
        payload.put("bowler", ball.getBowler());
        payload.put("runsScored", ball.getRunsScored());
        payload.put("extras", ball.getExtras());
        payload.put("extraType", ball.getExtraType());
        payload.put("legal", ball.getLegal());
        payload.put("wicket", ball.getWicket());
        payload.put("wicketType", ball.getWicketType());
        payload.put("commentary", ball.getCommentary());
        payload.put("createdAt", ball.getCreatedAt().toString());

        broadcastJson(ball.getMatchId(), payload);
    }

    public void broadcastJson(String matchId, Object payload) {
        Set<WebSocketSession> sessions = matchSessions.get(matchId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(payload);
            TextMessage message = new TextMessage(json);
            for (WebSocketSession session : sessions) {
                sendSafe(session, message);
            }
        } catch (Exception e) {
            log.error("Failed to serialize WS payload for match {}", matchId, e);
        }
    }

    private void sendSafe(WebSocketSession session, TextMessage message) {
        if (!session.isOpen()) {
            return;
        }
        synchronized (session) {
            try {
                session.sendMessage(message);
            } catch (IOException e) {
                log.warn("Failed to send WS message to session {}: {}", session.getId(), e.getMessage());
            }
        }
    }

    private String getQueryParam(URI uri, String key, String defaultValue) {
        if (uri == null || uri.getQuery() == null) {
            return defaultValue;
        }
        for (String param : uri.getQuery().split("&")) {
            String[] pair = param.split("=", 2);
            if (pair.length == 2 && pair[0].equals(key) && !pair[1].isBlank()) {
                return pair[1];
            }
        }
        return defaultValue;
    }
}