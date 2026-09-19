package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.HealthGoalRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.HealthGoalImportResponse;
import com.nqt.nutelyt_be.model.response.HealthGoalResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IHealthGoal {
    HealthGoalResponse create(HealthGoalRequest request);

    HealthGoalResponse getById(UUID id);

    PageResponse<HealthGoalResponse> getAll(PageRequest request);

    List<HealthGoalResponse> getActive();

    HealthGoalResponse update(UUID id, HealthGoalRequest request);

    HealthGoalResponse updateStatus(UUID id, boolean active);

    void delete(UUID id);

    HealthGoalImportResponse importExcel(MultipartFile file);

    HealthGoalImportResponse importExcel(MultipartFile file, int sheetNumber);
}
