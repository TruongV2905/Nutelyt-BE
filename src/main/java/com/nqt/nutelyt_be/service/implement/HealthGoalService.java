package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.mapper.HealthGoalMapper;
import com.nqt.nutelyt_be.model.request.HealthGoalRequest;
import com.nqt.nutelyt_be.model.response.HealthGoalImportResponse;
import com.nqt.nutelyt_be.model.response.HealthGoalResponse;
import com.nqt.nutelyt_be.repository.HealthGoalRepository;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import com.nqt.nutelyt_be.service.interfaces.IHealthGoal;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
public class HealthGoalService
        extends AbstractCatalogService<HealthGoal, HealthGoalRequest, HealthGoalResponse>
        implements IHealthGoal {
    private final HealthGoalMapper healthGoalMapper;
    private final HealthProfileRepository healthProfileRepository;

    public HealthGoalService(
            HealthGoalRepository healthGoalRepository,
            HealthGoalMapper healthGoalMapper,
            HealthProfileRepository healthProfileRepository,
            Validator validator
    ) {
        super(healthGoalRepository, validator);
        this.healthGoalMapper = healthGoalMapper;
        this.healthProfileRepository = healthProfileRepository;
    }

    @Override
    @Transactional
    public HealthGoalImportResponse importExcel(MultipartFile file) {
        return importExcel(file, 1);
    }

    @Override
    @Transactional
    public HealthGoalImportResponse importExcel(MultipartFile file, int sheetNumber) {
        ImportResult result = importCatalog(file, sheetNumber);
        return HealthGoalImportResponse.builder()
                .totalRows(result.totalRows())
                .importedCount(result.importedCount())
                .build();
    }

    @Override
    protected String catalogName() {
        return "health goal";
    }

    @Override
    protected HealthGoalRequest newRequest() {
        return new HealthGoalRequest();
    }

    @Override
    protected HealthGoal toEntity(HealthGoalRequest request) {
        return healthGoalMapper.toEntity(request);
    }

    @Override
    protected HealthGoalResponse toResponse(HealthGoal entity) {
        return healthGoalMapper.toResponse(entity);
    }

    @Override
    protected HealthGoal updateEntity(HealthGoalRequest request, HealthGoal entity) {
        return healthGoalMapper.updateEntity(request, entity);
    }

    @Override
    protected boolean isInUse(UUID id) {
        return healthProfileRepository.existsByHealthGoalId(id);
    }
}
