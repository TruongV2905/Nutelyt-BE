package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.mapper.AllergyMapper;
import com.nqt.nutelyt_be.model.request.AllergyRequest;
import com.nqt.nutelyt_be.model.response.AllergyImportResponse;
import com.nqt.nutelyt_be.model.response.AllergyResponse;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import com.nqt.nutelyt_be.service.interfaces.IAllergy;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
public class AllergyService
        extends AbstractCatalogService<Allergy, AllergyRequest, AllergyResponse>
        implements IAllergy {
    private final AllergyMapper allergyMapper;
    private final HealthProfileRepository healthProfileRepository;

    public AllergyService(
            AllergyRepository allergyRepository,
            AllergyMapper allergyMapper,
            HealthProfileRepository healthProfileRepository,
            Validator validator
    ) {
        super(allergyRepository, validator);
        this.allergyMapper = allergyMapper;
        this.healthProfileRepository = healthProfileRepository;
    }

    @Override
    @Transactional
    public AllergyImportResponse importExcel(MultipartFile file) {
        return importExcel(file, 1);
    }

    @Override
    @Transactional
    public AllergyImportResponse importExcel(MultipartFile file, int sheetNumber) {
        ImportResult result = importCatalog(file, sheetNumber);
        return AllergyImportResponse.builder()
                .totalRows(result.totalRows())
                .importedCount(result.importedCount())
                .build();
    }

    @Override
    protected String catalogName() {
        return "allergy";
    }

    @Override
    protected AllergyRequest newRequest() {
        return new AllergyRequest();
    }

    @Override
    protected Allergy toEntity(AllergyRequest request) {
        return allergyMapper.toEntity(request);
    }

    @Override
    protected AllergyResponse toResponse(Allergy entity) {
        return allergyMapper.toResponse(entity);
    }

    @Override
    protected Allergy updateEntity(AllergyRequest request, Allergy entity) {
        return allergyMapper.updateEntity(request, entity);
    }

    @Override
    protected boolean isInUse(UUID id) {
        return healthProfileRepository.existsByAllergiesId(id);
    }
}
