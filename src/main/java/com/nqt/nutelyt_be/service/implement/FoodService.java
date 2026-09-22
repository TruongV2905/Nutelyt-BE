package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.constant.SortDirection;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodAlias;
import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.FoodMapper;
import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodSearchRequest;
import com.nqt.nutelyt_be.model.response.AdminFoodResponse;
import com.nqt.nutelyt_be.model.response.AdminFoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.model.response.FoodSummaryResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import com.nqt.nutelyt_be.repository.DietRepository;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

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
    AllergyRepository allergyRepository;
    DietRepository dietRepository;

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

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminFoodSummaryResponse> searchAdmin(AdminFoodSearchRequest request) {
        Pageable pageable = pageable(request);
        String normalizedSearch = foodNameNormalizer.normalize(request.getSearch());
        return PageResponse.fromPage(foodRepository
                .findAll(FoodSpecification.adminCatalog(request, normalizedSearch), pageable)
                .map(foodMapper::toAdminSummary));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminFoodResponse getAdminById(UUID id) {
        return toAdminDetail(requireFood(id));
    }

    @Override
    @Transactional
    public AdminFoodResponse create(AdminFoodRequest request) {
        Food food = Food.builder().sourceName("ADMIN").build();
        List<FoodAlias> aliases = apply(request, food);
        foodRepository.saveAndFlush(food);
        saveAliases(food, aliases, false);
        return toAdminDetail(food);
    }

    @Override
    @Transactional
    public AdminFoodResponse update(UUID id, AdminFoodRequest request) {
        Food food = requireFoodForUpdate(id);
        List<FoodAlias> aliases = apply(request, food);
        foodRepository.saveAndFlush(food);
        saveAliases(food, aliases, true);
        return toAdminDetail(food);
    }

    @Override
    @Transactional
    public AdminFoodResponse updateStatus(UUID id, Boolean isActive) {
        if (isActive == null) throw new GlobalException(ErrorCode.DATA_INVALID, "food status is required");
        Food food = requireFoodForUpdate(id);
        food.setIsActive(isActive);
        foodRepository.saveAndFlush(food);
        return toAdminDetail(food);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Food food = requireFoodForUpdate(id);
        food.setIsActive(false);
        foodRepository.saveAndFlush(food);
    }

    private Food requireFood(UUID id) {
        return foodRepository.findById(id)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "food not found"));
    }

    private Food requireFoodForUpdate(UUID id) {
        return foodRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "food not found"));
    }

    private List<FoodAlias> apply(AdminFoodRequest request, Food food) {
        if (request == null || request.getName() == null || request.getName().isBlank() || request.getType() == null)
            throw new GlobalException(ErrorCode.DATA_INVALID, "food name and type are required");
        if (food.getId() != null && food.getType() != request.getType()) {
            if (request.getType() != FoodType.DISH && foodRepository.isRecipeOutput(food.getId()))
                throw new GlobalException(ErrorCode.CONFLICT, "a recipe output food must remain a dish");
            if (request.getType() != FoodType.INGREDIENT && request.getType() != FoodType.SEASONING
                    && foodRepository.isRecipeIngredient(food.getId()))
                throw new GlobalException(ErrorCode.CONFLICT, "a recipe ingredient must remain an ingredient or seasoning");
        }
        List<FoodAlias> aliases = resolveAliases(request.getAliases());
        Set<Allergy> allergies = resolveAllergies(request.getAllergyIds());
        Set<String> dietCodes = resolveDietCodes(request.getIncompatibleDietCodes());
        foodMapper.updateAdmin(request, food);
        food.setName(request.getName().strip());
        food.setNormalizedName(foodNameNormalizer.normalize(request.getName()));
        food.setBarcode(request.getBarcode() == null ? null : request.getBarcode().strip());
        food.setSafetyReviewed(Boolean.TRUE.equals(request.getSafetyReviewed()));
        if (request.getIsActive() != null) food.setIsActive(request.getIsActive());
        food.getAllergies().clear();
        food.getAllergies().addAll(allergies);
        food.getIncompatibleDietCodes().clear();
        food.getIncompatibleDietCodes().addAll(dietCodes);
        return aliases;
    }

    private List<FoodAlias> resolveAliases(List<String> names) {
        if (names == null) return List.of();
        Set<String> normalizedNames = new LinkedHashSet<>();
        List<FoodAlias> aliases = new ArrayList<>();
        for (String name : names) {
            String normalized = foodNameNormalizer.normalize(name);
            if (normalized == null || name.length() > 255 || !normalizedNames.add(normalized))
                throw new GlobalException(ErrorCode.DATA_INVALID, "food aliases must be nonblank and distinct after normalization");
            aliases.add(FoodAlias.builder().alias(name.strip()).normalizedAlias(normalized).build());
        }
        return aliases;
    }

    private Set<Allergy> resolveAllergies(Set<UUID> ids) {
        if (ids == null || ids.isEmpty()) return Set.of();
        if (ids.stream().anyMatch(java.util.Objects::isNull))
            throw new GlobalException(ErrorCode.DATA_INVALID, "allergy identifiers are required");
        List<Allergy> allergies = allergyRepository.findAllByIdInAndIsActiveTrue(ids);
        if (allergies.size() != ids.size())
            throw new GlobalException(ErrorCode.DATA_INVALID, "allergies must exist and be active");
        return new LinkedHashSet<>(allergies);
    }

    private Set<String> resolveDietCodes(Set<String> codes) {
        if (codes == null || codes.isEmpty()) return Set.of();
        Map<String, String> activeCodes = new LinkedHashMap<>();
        for (Diet diet : dietRepository.findAllByIsActiveTrueOrderByDisplayOrderAscNameAsc())
            activeCodes.put(diet.getCode().toLowerCase(Locale.ROOT), diet.getCode());
        Set<String> canonicalCodes = new LinkedHashSet<>();
        for (String code : codes) {
            String canonical = code == null ? null : activeCodes.get(code.strip().toLowerCase(Locale.ROOT));
            if (canonical == null) throw new GlobalException(ErrorCode.DATA_INVALID, "diet codes must exist and be active");
            canonicalCodes.add(canonical);
        }
        return canonicalCodes;
    }

    private void saveAliases(Food food, List<FoodAlias> aliases, boolean replace) {
        if (replace) foodAliasRepository.deleteAllByFoodId(food.getId());
        aliases.forEach(alias -> alias.setFood(food));
        if (!aliases.isEmpty()) foodAliasRepository.saveAllAndFlush(aliases);
    }

    private AdminFoodResponse toAdminDetail(Food food) {
        AdminFoodResponse response = foodMapper.toAdminDetail(food);
        response.setNutrients(nutritionService.getAdminFoodNutrients(food.getId()));
        response.setAliases(foodAliasRepository.findAllByFoodIdOrderByAliasAsc(food.getId()).stream()
                .map(FoodAlias::getAlias).toList());
        response.setAllergyIds(food.getAllergies().stream().map(Allergy::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new)));
        response.setIncompatibleDietCodes(new LinkedHashSet<>(food.getIncompatibleDietCodes()));
        return response;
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
