package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchRepository extends JpaRepository<Match, String> {
}