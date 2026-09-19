package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.HealthGoalRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.HealthGoalImportResponse;
import com.nqt.nutelyt_be.model.response.HealthGoalResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface IHealthGoal {
    HealthGoalResponse create(HealthGoalRequest request);

    HealthGoalResponse getById(UUID id);

    PageResponse<HealthGoalResponse> getAll(PageRequest request);

    HealthGoalResponse update(UUID id, HealthGoalRequest request);

    void delete(UUID id);

    HealthGoalImportResponse importExcel(MultipartFile file);
}
