package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.SortDirection;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.FoodMapper;
import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.service.interfaces.IFood;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import com.nqt.nutelyt_be.specification.FoodSpecification;
import com.nqt.nutelyt_be.utils.PageUtil;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FoodService implements IFood {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SEARCH_LENGTH = 255;
    private static final Set<String> SORT_FIELDS =
            Set.of("name", "type", "category", "createdAt", "updatedAt");

    FoodRepository foodRepository;
    FoodAliasRepository foodAliasRepository;
    FoodMapper foodMapper;
    FoodNameNormalizer foodNameNormalizer;
    INutrition nutritionService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FoodSummaryResponse> search(FoodSearchRequest request) {
        Pageable pageable = pageable(request);
        String normalizedSearch = foodNameNormalizer.normalize(request.getSearch());
        return PageResponse.fromPage(foodRepository
                .findAll(FoodSpecification.activeCatalog(request, normalizedSearch), pageable)
                .map(foodMapper::toSummary));
    }

    @Override
    @Transactional(readOnly = true)
    public FoodDetailResponse getById(UUID id) {
        Food food = foodRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "food not found"));
        return toDetail(food);
    }

    @Override
    @Transactional(readOnly = true)
    public FoodDetailResponse getByBarcode(String barcode) {
        String normalizedBarcode = barcode == null ? null : barcode.strip();
        if (normalizedBarcode == null || normalizedBarcode.isEmpty() || normalizedBarcode.length() > 100) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "barcode must contain 1 to 100 characters");
        }
        List<Food> matches = foodRepository.findAllByBarcodeAndIsActiveTrue(normalizedBarcode);
        if (matches.isEmpty()) {
            throw new GlobalException(ErrorCode.NOT_FOUND, "food barcode not found");
        }
        if (matches.size() > 1) {
            throw new GlobalException(ErrorCode.CONFLICT, "multiple active foods share this barcode");
        }
        return toDetail(matches.getFirst());
    }

    private FoodDetailResponse toDetail(Food food) {
        FoodDetailResponse response = foodMapper.toDetail(food);
        response.setNutrients(nutritionService.getFoodNutrients(food.getId()));
        response.setAliases(foodAliasRepository.findAllByFoodIdOrderByAliasAsc(food.getId()).stream()
                .map(alias -> alias.getAlias())
                .toList());
        return response;
    }

    private Pageable pageable(FoodSearchRequest request) {
        if (request == null) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "food search request is required");
        }
        validateCommonPageFields(request.getSearch(), request.getSize(), request.getSortBy(), request.getDirection());
        return PageUtil.createPageable(request, request.getSortBy());
    }

    private void validateCommonPageFields(
            String search,
            int size,
            String sortBy,
            SortDirection direction
    ) {
        if (size > MAX_PAGE_SIZE) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "page size must not exceed " + MAX_PAGE_SIZE);
        }
        if (search != null && search.length() > MAX_SEARCH_LENGTH) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "search must not exceed 255 characters");
        }
        if (sortBy == null || !SORT_FIELDS.contains(sortBy)) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "unsupported food sort field");
        }
        if (direction == null) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "sort direction is required");
        }
    }
}
