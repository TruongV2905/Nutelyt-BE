package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.AiMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface AiMessageRepository extends JpaRepository<AiMessage, UUID> {
    Page<AiMessage> findAllByConversationId(UUID conversationId, Pageable pageable);
    List<AiMessage> findTop12ByConversationIdOrderByCreatedAtDescIdDesc(UUID conversationId);
}

