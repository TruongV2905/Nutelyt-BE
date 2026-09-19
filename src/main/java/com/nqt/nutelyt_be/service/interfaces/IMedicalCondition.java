package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.MedicalConditionRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.MedicalConditionImportResponse;
import com.nqt.nutelyt_be.model.response.MedicalConditionResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IMedicalCondition {
    MedicalConditionResponse create(MedicalConditionRequest request);

    MedicalConditionResponse getById(UUID id);

    PageResponse<MedicalConditionResponse> getAll(PageRequest request);

    List<MedicalConditionResponse> getActive();

    MedicalConditionResponse update(UUID id, MedicalConditionRequest request);

    MedicalConditionResponse updateStatus(UUID id, boolean active);

    void delete(UUID id);

    MedicalConditionImportResponse importExcel(MultipartFile file);

    MedicalConditionImportResponse importExcel(MultipartFile file, int sheetNumber);
}
