package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.entity.MedicalCondition;
import com.nqt.nutelyt_be.mapper.MedicalConditionMapper;
import com.nqt.nutelyt_be.model.request.MedicalConditionRequest;
import com.nqt.nutelyt_be.model.response.MedicalConditionImportResponse;
import com.nqt.nutelyt_be.model.response.MedicalConditionResponse;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import com.nqt.nutelyt_be.repository.MedicalConditionRepository;
import com.nqt.nutelyt_be.service.interfaces.IMedicalCondition;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
public class MedicalConditionService
        extends AbstractCatalogService<MedicalCondition, MedicalConditionRequest, MedicalConditionResponse>
        implements IMedicalCondition {
    private final MedicalConditionMapper medicalConditionMapper;
    private final HealthProfileRepository healthProfileRepository;

    public MedicalConditionService(
            MedicalConditionRepository medicalConditionRepository,
            MedicalConditionMapper medicalConditionMapper,
            HealthProfileRepository healthProfileRepository,
            Validator validator
    ) {
        super(medicalConditionRepository, validator);
        this.medicalConditionMapper = medicalConditionMapper;
        this.healthProfileRepository = healthProfileRepository;
    }

    @Override
    @Transactional
    public MedicalConditionImportResponse importExcel(MultipartFile file) {
        return importExcel(file, 1);
    }

    @Override
    @Transactional
    public MedicalConditionImportResponse importExcel(MultipartFile file, int sheetNumber) {
        ImportResult result = importCatalog(file, sheetNumber);
        return MedicalConditionImportResponse.builder()
                .totalRows(result.totalRows())
                .importedCount(result.importedCount())
                .build();
    }

    @Override
    protected String catalogName() {
        return "medical condition";
    }

    @Override
    protected MedicalConditionRequest newRequest() {
        return new MedicalConditionRequest();
    }

    @Override
    protected MedicalCondition toEntity(MedicalConditionRequest request) {
        return medicalConditionMapper.toEntity(request);
    }

    @Override
    protected MedicalConditionResponse toResponse(MedicalCondition entity) {
        return medicalConditionMapper.toResponse(entity);
    }

    @Override
    protected MedicalCondition updateEntity(MedicalConditionRequest request, MedicalCondition entity) {
        return medicalConditionMapper.updateEntity(request, entity);
    }

    @Override
    protected boolean isInUse(UUID id) {
        return healthProfileRepository.existsByMedicalConditionsId(id);
    }
}
