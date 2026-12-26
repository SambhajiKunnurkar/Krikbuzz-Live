package com.krikbuzz.backend.service;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.websocket.MatchWebSocketHandler;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Service
@RequiredArgsConstructor
public class BallSimulatorService {

    public static final String DEMO_MATCH_ID = "demo";
    private static final int MAX_OVERS = 20;
    private static final int MAX_WICKETS = 10;

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final MatchWebSocketHandler webSocketHandler;
    private final PredictionScoringService scoringService;
    private final GeminiCommentaryService commentaryService;
    private final Random random = new Random();
    private final Map<String, CreaseState> creaseStates = new ConcurrentHashMap<>();

    private static final List<String> BATTERS = List.of(
        "R. Sharma", "V. Kohli", "S. Gill", "S. Iyer", "K.L. Rahul",
        "H. Pandya", "R. Jadeja", "R. Pant", "A. Patel", "J. Bumrah", "M. Siraj"
    );

    private static final List<String> BOWLERS = List.of(
        "M. Starc", "P. Cummins", "J. Hazlewood", "A. Zampa", "G. Maxwell"
    );

    private static class CreaseState {
        int striker = 0;
        int nonStriker = 1;
        int nextBatter = 2;
    }

    @Scheduled(fixedRate = 3000)
    @Transactional
    public void tickDemoMatch() {
        simulateNextBall(DEMO_MATCH_ID);
    }

    @Transactional
    public Ball simulateNextBall(String matchId) {
        Match match = matchRepository.findById(matchId).orElseGet(() -> createDemoMatch(matchId));

        if (match.getWickets() >= MAX_WICKETS || match.getLegalBalls() >= MAX_OVERS * 6) {
            ballRepository.deleteByMatchId(matchId);
            ballRepository.flush();
            creaseStates.put(matchId, new CreaseState());
            match.setCurrentInnings(1);
            match.setTotalRuns(0);
            match.setWickets(0);
            match.setLegalBalls(0);
            match.setLastSeq(0);
            match.setStatus("LIVE");
            match.setInningsSummary(null);
            match.setUpdatedAt(Instant.now());
            matchRepository.save(match);
            log.info("Reset match '{}' for a fresh live loop", matchId);
        }

        CreaseState crease = creaseStates.computeIfAbsent(matchId, k -> {
            CreaseState cs = new CreaseState();
            cs.striker = Math.min(match.getWickets(), BATTERS.size() - 1);
            cs.nonStriker = Math.min(match.getWickets() + 1, BATTERS.size() - 1);
            cs.nextBatter = Math.min(match.getWickets() + 2, BATTERS.size() - 1);
            return cs;
        });

        int nextSeq = match.getLastSeq() + 1;
        int overNumber = match.getLegalBalls() / 6;
        int ballInOver = (match.getLegalBalls() % 6) + 1;

        String batter = BATTERS.get(Math.min(crease.striker, BATTERS.size() - 1));
        String bowler = BOWLERS.get(overNumber % BOWLERS.size());

        int roll = random.nextInt(100);
        int runsScored = 0;
        int extras = 0;
        String extraType = null;
        boolean legal = true;
        boolean wicket = false;
        String wicketType = null;

        if (roll < 5) {
            wicket = true;
            wicketType = random.nextBoolean() ? "CAUGHT" : "BOWLED";
        } else if (roll < 10) {
            extras = 1;
            extraType = random.nextBoolean() ? "WIDE" : "NO_BALL";
            legal = false;
        } else if (roll < 35) {
            runsScored = 0;
        } else if (roll < 65) {
            runsScored = 1;
        } else if (roll < 78) {
            runsScored = 2;
        } else if (roll < 92) {
            runsScored = 4;
        } else {
            runsScored = 6;
        }

        Ball ball = Ball.builder()
            .matchId(matchId)
            .seq(nextSeq)
            .innings(match.getCurrentInnings())
            .overNumber(overNumber)
            .ballInOver(legal ? ballInOver : Math.max(0, match.getLegalBalls() % 6))
            .batter(batter)
            .bowler(bowler)
            .runsScored(runsScored)
            .extras(extras)
            .extraType(extraType)
            .legal(legal)
            .wicket(wicket)
            .wicketType(wicketType)
            .createdAt(Instant.now())
            .build();

        Ball savedBall = ballRepository.save(ball);

        match.setTotalRuns(match.getTotalRuns() + runsScored + extras);
        if (wicket) {
            match.setWickets(match.getWickets() + 1);
            crease.striker = Math.min(crease.nextBatter, BATTERS.size() - 1);
            crease.nextBatter++;
        } else if (runsScored % 2 == 1) {
            int temp = crease.striker;
            crease.striker = crease.nonStriker;
            crease.nonStriker = temp;
        }

        if (legal) {
            match.setLegalBalls(match.getLegalBalls() + 1);
        }
        match.setLastSeq(nextSeq);
        match.setUpdatedAt(Instant.now());
        matchRepository.save(match);

        webSocketHandler.broadcastBall(savedBall);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                commentaryService.generateAndBroadcast(savedBall);
            }
        });

        if (legal && match.getLegalBalls() % 6 == 0) {
            int temp = crease.striker;
            crease.striker = crease.nonStriker;
            crease.nonStriker = temp;
            scoringService.scoreOver(matchId, match.getCurrentInnings(), overNumber);
        }

        log.info("Match {} | seq={} | {}.{} | {} runs{}", matchId, nextSeq, overNumber,
            ball.getBallInOver(), runsScored + extras, wicket ? " WICKET!" : "");

        return savedBall;
    }

    private Match createDemoMatch(String matchId) {
        Match match = Match.builder()
            .id(matchId)
            .title("IND vs AUS - Live T20 Demo")
            .teamA("IND")
            .teamB("AUS")
            .status("LIVE")
            .currentInnings(1)
            .totalRuns(0)
            .wickets(0)
            .legalBalls(0)
            .lastSeq(0)
            .updatedAt(Instant.now())
            .build();
        return matchRepository.save(match);
    }
}