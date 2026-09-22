package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.AiGenerationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface AiGenerationLogRepository extends JpaRepository<AiGenerationLog, UUID> {
    
}

