package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.ChatMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findTop50ByMatchIdOrderByCreatedAtDesc(String matchId);
}