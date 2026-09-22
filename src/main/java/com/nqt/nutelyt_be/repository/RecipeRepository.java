package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.entity.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RecipeRepository extends JpaRepository<Recipe, UUID>, JpaSpecificationExecutor<Recipe> {
    Optional<Recipe> findBySourceTypeAndSourceNameAndSourceExternalId(
            RecipeSourceType sourceType,
            String sourceName,
            String sourceExternalId
    );

    Optional<Recipe> findByFoodIdAndSourceTypeAndSourceName(
            UUID foodId,
            RecipeSourceType sourceType,
            String sourceName
    );

    @EntityGraph(attributePaths = "food")
    Optional<Recipe> findByIdAndIsActiveTrueAndFoodIsActiveTrueAndOwnerIsNullAndSourceTypeIn(
            UUID id,
            Collection<RecipeSourceType> sourceTypes
    );

    @EntityGraph(attributePaths = "food")
    Optional<Recipe> findByIdAndOwnerIsNullAndSourceTypeIn(UUID id, Collection<RecipeSourceType> sourceTypes);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select recipe from Recipe recipe where recipe.id = :id and recipe.owner is null and recipe.sourceType in :sourceTypes")
    Optional<Recipe> lockCatalogById(@Param("id") UUID id, @Param("sourceTypes") Collection<RecipeSourceType> sourceTypes);

    @Override
    @EntityGraph(attributePaths = "food")
    Page<Recipe> findAll(Specification<Recipe> specification, Pageable pageable);
}
