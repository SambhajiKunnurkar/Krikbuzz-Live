package com.krikbuzz.backend.model;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity
@Table(name = "matches")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Match {

    @Id
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String teamA;

    @Column(nullable = false)
    private String teamB;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private Integer currentInnings;

    @Column(nullable = false)
    private Integer totalRuns;

    @Column(nullable = false)
    private Integer wickets;

    @Column(nullable = false)
    private Integer legalBalls;

    @Column(nullable = false)
    private Integer lastSeq;

    @Column(columnDefinition = "TEXT")
    private String inningsSummary;

    @Column(nullable = false)
    private Instant updatedAt;
}