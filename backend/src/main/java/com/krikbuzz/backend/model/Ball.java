package com.krikbuzz.backend.model;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity
@Table(
    name = "balls",
    uniqueConstraints = @UniqueConstraint(columnNames = {"match_id", "seq"}),
    indexes = @Index(name = "idx_balls_match_seq", columnList = "match_id, seq")
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(nullable = false)
    private Integer seq;

    @Column(nullable = false)
    private Integer innings;

    @Column(nullable = false)
    private Integer overNumber;

    @Column(nullable = false)
    private Integer ballInOver;

    @Column(nullable = false)
    private String batter;

    @Column(nullable = false)
    private String bowler;

    @Column(nullable = false)
    private Integer runsScored;

    @Column(nullable = false)
    private Integer extras;

    private String extraType;

    @Column(nullable = false)
    private Boolean legal;

    @Column(nullable = false)
    private Boolean wicket;

    private String wicketType;

    @Column(columnDefinition = "TEXT")
    private String commentary;

    @Column(nullable = false)
    private Instant createdAt;
}