package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.DietRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.DietImportResponse;
import com.nqt.nutelyt_be.model.response.DietResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IDiet {
    DietResponse create(DietRequest request);

    DietResponse getById(UUID id);

    PageResponse<DietResponse> getAll(PageRequest request);

    List<DietResponse> getActive();

    DietResponse update(UUID id, DietRequest request);

    DietResponse updateStatus(UUID id, boolean active);

    void delete(UUID id);

    DietImportResponse importExcel(MultipartFile file);

    DietImportResponse importExcel(MultipartFile file, int sheetNumber);
}
