package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.entity.Food;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FoodRepository extends JpaRepository<Food, UUID>, JpaSpecificationExecutor<Food> {
    @org.springframework.data.jpa.repository.Query("""
            select distinct f from Food f left join FoodAlias a on a.food = f
            where f.isActive = true and f.type in (
                com.nqt.nutelyt_be.constant.FoodType.INGREDIENT,
                com.nqt.nutelyt_be.constant.FoodType.SEASONING)
            and (f.normalizedName = :name or lower(f.name) = :name
                or (a.normalizedAlias = :name and not exists (
                    select 1 from Food exactFood
                    where exactFood.isActive = true and exactFood.type in (
                        com.nqt.nutelyt_be.constant.FoodType.INGREDIENT,
                        com.nqt.nutelyt_be.constant.FoodType.SEASONING)
                    and (exactFood.normalizedName = :name or lower(exactFood.name) = :name)
                )))
            """)
    List<Food> resolveIngredient(@org.springframework.data.repository.query.Param("name") String name);

    Optional<Food> findBySourceNameAndSourceExternalId(String sourceName, String sourceExternalId);

    List<Food> findAllByNormalizedNameAndTypeIn(String normalizedName, Collection<FoodType> types);

    Optional<Food> findByIdAndIsActiveTrue(UUID id);

    List<Food> findAllByBarcodeAndIsActiveTrue(String barcode);

    boolean existsByIdAndIsActiveTrue(UUID id);
}
