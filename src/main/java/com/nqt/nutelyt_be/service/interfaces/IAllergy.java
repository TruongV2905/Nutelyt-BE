package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.AllergyRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.AllergyImportResponse;
import com.nqt.nutelyt_be.model.response.AllergyResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IAllergy {
    AllergyResponse create(AllergyRequest request);

    AllergyResponse getById(UUID id);

    PageResponse<AllergyResponse> getAll(PageRequest request);

    List<AllergyResponse> getActive();

    AllergyResponse update(UUID id, AllergyRequest request);

    AllergyResponse updateStatus(UUID id, boolean active);

    void delete(UUID id);

    AllergyImportResponse importExcel(MultipartFile file);

    AllergyImportResponse importExcel(MultipartFile file, int sheetNumber);
}
