package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.mapper.DietMapper;
import com.nqt.nutelyt_be.model.request.DietRequest;
import com.nqt.nutelyt_be.model.response.DietImportResponse;
import com.nqt.nutelyt_be.model.response.DietResponse;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import com.nqt.nutelyt_be.service.interfaces.IDiet;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
public class DietService
        extends AbstractCatalogService<Diet, DietRequest, DietResponse>
        implements IDiet {
    private final DietMapper dietMapper;
    private final HealthProfileRepository healthProfileRepository;

    public DietService(
            DietRepository dietRepository,
            DietMapper dietMapper,
            HealthProfileRepository healthProfileRepository,
            Validator validator
    ) {
        super(dietRepository, validator);
        this.dietMapper = dietMapper;
        this.healthProfileRepository = healthProfileRepository;
    }

    @Override
    @Transactional
    public DietImportResponse importExcel(MultipartFile file) {
        return importExcel(file, 1);
    }

    @Override
    @Transactional
    public DietImportResponse importExcel(MultipartFile file, int sheetNumber) {
        ImportResult result = importCatalog(file, sheetNumber);
        return DietImportResponse.builder()
                .totalRows(result.totalRows())
                .importedCount(result.importedCount())
                .build();
    }

    @Override
    protected String catalogName() {
        return "diet";
    }

    @Override
    protected DietRequest newRequest() {
        return new DietRequest();
    }

    @Override
    protected Diet toEntity(DietRequest request) {
        return dietMapper.toEntity(request);
    }

    @Override
    protected DietResponse toResponse(Diet entity) {
        return dietMapper.toResponse(entity);
    }

    @Override
    protected Diet updateEntity(DietRequest request, Diet entity) {
        return dietMapper.updateEntity(request, entity);
    }

    @Override
    protected boolean isInUse(UUID id) {
        return healthProfileRepository.existsByDietId(id);
    }
}
