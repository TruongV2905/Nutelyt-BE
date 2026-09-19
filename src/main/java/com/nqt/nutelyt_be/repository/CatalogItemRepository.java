package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.CatalogItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@NoRepositoryBean
public interface CatalogItemRepository<T extends CatalogItem> extends JpaRepository<T, UUID> {
    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, UUID id);

    List<T> findAllByCodeIn(Collection<String> codes);

    Optional<T> findByIdAndIsActiveTrue(UUID id);

    List<T> findAllByIdInAndIsActiveTrue(Collection<UUID> ids);

    List<T> findAllByIsActiveTrueOrderByDisplayOrderAscNameAsc();
}
