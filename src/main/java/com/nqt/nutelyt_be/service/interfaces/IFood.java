package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;

import java.util.UUID;

public interface IFood {
    PageResponse<FoodSummaryResponse> search(FoodSearchRequest request);

    FoodDetailResponse getById(UUID id);

    FoodDetailResponse getByBarcode(String barcode);
}
