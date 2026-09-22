package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.AiConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface AiConversationRepository extends JpaRepository<AiConversation, UUID> {
    Optional<AiConversation> findByIdAndUserId(UUID id, UUID userId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from AiConversation c where c.id = :id and c.user.id = :userId")
    Optional<AiConversation> lockByIdAndUserId(UUID id, UUID userId);
    Page<AiConversation> findAllByUserId(UUID userId, Pageable pageable);
}
