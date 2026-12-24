package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private static final Set<String> VALID_BUCKETS = Set.of("0-5", "6-10", "11+");

    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;

    public record PredictionRequest(
        @NotNull Integer innings,
        @NotNull Integer over,
        @NotBlank String bucket
    ) {}

    @PostMapping
    public ResponseEntity<?> createPrediction(
        @PathVariable String id,
        @Valid @RequestBody PredictionRequest req,
        Authentication authentication
    ) {
        if (!VALID_BUCKETS.contains(req.bucket())) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Bucket must be one of: 0-5, 6-10, 11+"));
        }

        Match match = matchRepository.findById(id).orElse(null);
        if (match == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Match not found"));
        }

        int currentOver = match.getLegalBalls() / 6;
        if (req.innings() < match.getCurrentInnings() ||
            (req.innings().equals(match.getCurrentInnings()) && req.over() <= currentOver)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "Over has already started or completed"));
        }

        Long userId = Long.parseLong(authentication.getName());
        boolean exists = predictionRepository.existsByMatchIdAndUserIdAndInningsAndOverNumber(
            id, userId, req.innings(), req.over()
        );
        if (exists) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "Prediction already submitted for this over"));
        }

        Prediction prediction = Prediction.builder()
            .matchId(id)
            .userId(userId)
            .innings(req.innings())
            .overNumber(req.over())
            .bucket(req.bucket())
            .pointsAwarded(0)
            .scored(false)
            .createdAt(Instant.now())
            .build();

        Prediction saved = predictionRepository.save(prediction);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}