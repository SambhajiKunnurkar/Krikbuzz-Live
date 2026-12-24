package com.krikbuzz.backend.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.repository.BallRepository;
import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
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

    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Set<WebSocketSession>> matchSessions = new ConcurrentHashMap<>();
    private final Map<String, Queue<String>> replayBuffers = new ConcurrentHashMap<>();
    private final Map<String, Boolean> replayingFlags = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String matchId = getQueryParam(session.getUri(), "matchId", "demo");
        int since = parseIntParam(getQueryParam(session.getUri(), "since", "-1"), -1);

        session.getAttributes().put("matchId", matchId);
        matchSessions
            .computeIfAbsent(matchId, k -> ConcurrentHashMap.newKeySet())
            .add(session);

        if (since >= 0) {
            replayMissedBalls(session, matchId, since);
        }

        log.info("WS connected: sessionId={} matchId={} since={} active={}",
            session.getId(), matchId, since, matchSessions.get(matchId).size());
    }

    private void replayMissedBalls(WebSocketSession session, String matchId, int since) {
        String sessionId = session.getId();
        Queue<String> buffer = new ConcurrentLinkedQueue<>();
        replayBuffers.put(sessionId, buffer);
        replayingFlags.put(sessionId, true);

        int lastSentSeq = since;
        try {
            List<Ball> missedBalls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since);
            for (Ball ball : missedBalls) {
                String json = objectMapper.writeValueAsString(toBallPayload(ball));
                sendSafe(session, new TextMessage(json));
                lastSentSeq = Math.max(lastSentSeq, ball.getSeq());
            }

            String bufferedJson;
            while ((bufferedJson = buffer.poll()) != null) {
                JsonNode node = objectMapper.readTree(bufferedJson);
                if (node.has("seq")) {
                    int seq = node.get("seq").asInt();
                    if (seq <= lastSentSeq) {
                        continue;
                    }
                    lastSentSeq = seq;
                }
                sendSafe(session, new TextMessage(bufferedJson));
            }
        } catch (Exception e) {
            log.warn("Replay failed for session {} match {}: {}", sessionId, matchId, e.getMessage());
        } finally {
            replayingFlags.remove(sessionId);
            replayBuffers.remove(sessionId);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String sessionId = session.getId();
        replayingFlags.remove(sessionId);
        replayBuffers.remove(sessionId);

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
        log.info("WS closed: sessionId={} matchId={}", sessionId, matchId);
    }

    public void broadcastBall(Ball ball) {
        broadcastJson(ball.getMatchId(), toBallPayload(ball));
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
                if (Boolean.TRUE.equals(replayingFlags.get(session.getId()))) {
                    Queue<String> buffer = replayBuffers.get(session.getId());
                    if (buffer != null) {
                        buffer.offer(json);
                    }
                } else {
                    sendSafe(session, message);
                }
            }
        } catch (Exception e) {
            log.error("Failed to serialize WS payload for match {}", matchId, e);
        }
    }

    private Map<String, Object> toBallPayload(Ball ball) {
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
        return payload;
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

    private int parseIntParam(String value, int defaultValue) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}