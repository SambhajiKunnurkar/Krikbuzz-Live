package com.krikbuzz.backend.model;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;

@Entity
@Table(
    name = "predictions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"match_id", "user_id", "innings", "over_number"})
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Integer innings;

    @Column(name = "over_number", nullable = false)
    private Integer overNumber;

    @Column(nullable = false)
    private String bucket;

    private Integer pointsAwarded;

    @Column(nullable = false)
    private Boolean scored;

    @Column(nullable = false)
    private Instant createdAt;
}