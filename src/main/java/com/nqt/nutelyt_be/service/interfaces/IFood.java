package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodSearchRequest;
import com.nqt.nutelyt_be.model.response.AdminFoodResponse;
import com.nqt.nutelyt_be.model.response.AdminFoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;

import java.util.UUID;

public interface IFood {
    PageResponse<FoodSummaryResponse> search(FoodSearchRequest request);

    FoodDetailResponse getById(UUID id);

    FoodDetailResponse getByBarcode(String barcode);

    PageResponse<AdminFoodSummaryResponse> searchAdmin(AdminFoodSearchRequest request);

    AdminFoodResponse getAdminById(UUID id);

    AdminFoodResponse create(AdminFoodRequest request);

    AdminFoodResponse update(UUID id, AdminFoodRequest request);

    AdminFoodResponse updateStatus(UUID id, Boolean isActive);

    void delete(UUID id);
}
