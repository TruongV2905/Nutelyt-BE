package com.nqt.nutelyt_be.repository;
import com.nqt.nutelyt_be.entity.RecipeAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.*;
public interface RecipeAdjustmentRepository extends JpaRepository<RecipeAdjustment, UUID> {
    Optional<RecipeAdjustment> findByIdAndUserId(UUID id, UUID userId);
}

