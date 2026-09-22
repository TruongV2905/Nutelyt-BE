package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Allergy;
import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodAlias;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.FoodMapper;
import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodSearchRequest;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminFoodServiceTest {
    private final FoodRepository foods = mock(FoodRepository.class);
    private final FoodAliasRepository aliases = mock(FoodAliasRepository.class);
    private final AllergyRepository allergies = mock(AllergyRepository.class);
    private final DietRepository diets = mock(DietRepository.class);
    private final INutrition nutrition = mock(INutrition.class);
    private final FoodService service = new FoodService(foods, aliases, Mappers.getMapper(FoodMapper.class),
            new FoodNameNormalizer(), nutrition, allergies, diets);

    @Test
    void createsNormalizedAdminFoodWithSafeDefaultsAndDistinctAliases() {
        UUID id = UUID.randomUUID();
        when(foods.saveAndFlush(any(Food.class))).thenAnswer(invocation -> {
            Food food = invocation.getArgument(0);
            food.setId(id);
            return food;
        });
        AdminFoodRequest request = request("  Thịt   Gà  ", FoodType.INGREDIENT);
        request.setAliases(List.of(" Chicken ", "Thịt gà ta"));

        var response = service.create(request);

        assertEquals(id, response.getId());
        assertEquals("Thịt   Gà", response.getName());
        assertEquals("thịt gà", response.getNormalizedName());
        assertEquals(FoodType.INGREDIENT, response.getType());
        assertEquals("ADMIN", response.getSourceName());
        assertNull(response.getSourceExternalId());
        assertTrue(response.getIsActive());
        assertFalse(response.getSafetyReviewed());
        assertTrue(response.getAllergyIds().isEmpty());
        assertTrue(response.getIncompatibleDietCodes().isEmpty());
        ArgumentCaptor<List<FoodAlias>> saved = ArgumentCaptor.forClass(List.class);
        verify(aliases).saveAllAndFlush(saved.capture());
        assertEquals(List.of("Chicken", "Thịt gà ta"), saved.getValue().stream().map(FoodAlias::getAlias).toList());
        assertEquals(List.of("chicken", "thịt gà ta"), saved.getValue().stream().map(FoodAlias::getNormalizedAlias).toList());
        assertTrue(saved.getValue().stream().allMatch(alias -> id.equals(alias.getFood().getId())));
    }

    @Test
    void rejectsAliasesThatBecomeDuplicatesBeforeWritingAnything() {
        AdminFoodRequest request = request("Gà", FoodType.INGREDIENT);
        request.setAliases(List.of("  Thịt   Gà ", "thịt gà"));

        assertError(ErrorCode.DATA_INVALID, () -> service.create(request));

        verifyNoInteractions(foods, aliases, allergies, diets, nutrition);
    }

    @Test
    void updateReplacesCollectionsButPreservesImportedIdentityAndOmittedStatus() {
        Food food = existing(FoodType.INGREDIENT, false);
        food.setSourceName("dataset-source");
        food.setSourceExternalId("external-123");
        food.setSafetyReviewed(true);
        food.getAllergies().add(Allergy.builder().id(UUID.randomUUID()).code("MILK").build());
        food.getIncompatibleDietCodes().add("VEGAN");
        food.setBrand("old brand");
        AdminFoodRequest request = request("Tên mới", FoodType.INGREDIENT);

        var response = service.update(food.getId(), request);

        assertEquals("Tên mới", response.getName());
        assertEquals("dataset-source", response.getSourceName());
        assertEquals("external-123", response.getSourceExternalId());
        assertFalse(response.getIsActive());
        assertFalse(response.getSafetyReviewed());
        assertNull(response.getBrand());
        assertTrue(response.getAllergyIds().isEmpty());
        assertTrue(response.getIncompatibleDietCodes().isEmpty());
        verify(aliases).deleteAllByFoodId(food.getId());
        verify(aliases, never()).saveAllAndFlush(any());
    }

    @Test
    void acceptsActiveSafetyReferencesAndStoresCanonicalDietCodes() {
        Food food = existing(FoodType.INGREDIENT, true);
        Allergy allergy = Allergy.builder().id(UUID.randomUUID()).code("MILK").isActive(true).build();
        Diet diet = Diet.builder().id(UUID.randomUUID()).code("VEGAN").isActive(true).build();
        when(allergies.findAllByIdInAndIsActiveTrue(Set.of(allergy.getId()))).thenReturn(List.of(allergy));
        when(diets.findAllByIsActiveTrueOrderByDisplayOrderAscNameAsc()).thenReturn(List.of(diet));
        AdminFoodRequest request = request("Sữa", FoodType.INGREDIENT);
        request.setAllergyIds(Set.of(allergy.getId()));
        request.setIncompatibleDietCodes(Set.of(" vegan "));
        request.setSafetyReviewed(true);

        var response = service.update(food.getId(), request);

        assertTrue(response.getSafetyReviewed());
        assertEquals(Set.of(allergy.getId()), response.getAllergyIds());
        assertEquals(Set.of("VEGAN"), response.getIncompatibleDietCodes());
    }

    @Test
    void rejectsMissingOrInactiveAllergyAndDietReferencesWithoutMutatingFood() {
        Food food = existing(FoodType.INGREDIENT, true);
        AdminFoodRequest request = request("Changed", FoodType.INGREDIENT);
        request.setAllergyIds(Set.of(UUID.randomUUID()));
        assertError(ErrorCode.DATA_INVALID, () -> service.update(food.getId(), request));
        request.setAllergyIds(Set.of());
        request.setIncompatibleDietCodes(Set.of("UNKNOWN_DIET"));
        assertError(ErrorCode.DATA_INVALID, () -> service.update(food.getId(), request));
        assertEquals("Existing", food.getName());
        verify(foods, never()).saveAndFlush(any());
        verifyNoInteractions(aliases);
    }

    @Test
    void rejectsNullAllergyIdentifiersAtServiceBoundary() {
        AdminFoodRequest request = request("Gà", FoodType.INGREDIENT);
        request.setAllergyIds(new LinkedHashSet<>(java.util.Arrays.asList((UUID) null)));
        assertError(ErrorCode.DATA_INVALID, () -> service.create(request));
        verifyNoInteractions(foods, aliases);
    }

    @Test
    void protectsRecipeOutputAndIngredientTypeSemantics() {
        Food output = existing(FoodType.DISH, true);
        when(foods.isRecipeOutput(output.getId())).thenReturn(true);
        assertError(ErrorCode.CONFLICT, () -> service.update(output.getId(), request("Output", FoodType.INGREDIENT)));
        assertEquals(FoodType.DISH, output.getType());

        Food ingredient = existing(FoodType.INGREDIENT, true);
        when(foods.isRecipeIngredient(ingredient.getId())).thenReturn(true);
        assertError(ErrorCode.CONFLICT, () -> service.update(ingredient.getId(), request("Ingredient", FoodType.DISH)));
        assertError(ErrorCode.CONFLICT, () -> service.update(ingredient.getId(), request("Ingredient", FoodType.BEVERAGE)));
        assertError(ErrorCode.CONFLICT, () -> service.update(ingredient.getId(), request("Ingredient", FoodType.PACKAGED_PRODUCT)));
        assertEquals(FoodType.INGREDIENT, ingredient.getType());
        verify(foods, never()).saveAndFlush(any());
    }

    @Test
    void unusedFoodCanChangeTypeAndExplicitStatusCanReactivateIt() {
        Food food = existing(FoodType.DISH, false);
        AdminFoodRequest request = request("Ingredient", FoodType.INGREDIENT);
        request.setIsActive(true);

        var response = service.update(food.getId(), request);

        assertEquals(FoodType.INGREDIENT, response.getType());
        assertTrue(response.getIsActive());
    }

    @Test
    void adminCanReadInactiveFoodAndItsNutrientFactsWhilePublicReadRemainsHidden() {
        Food food = existing(FoodType.INGREDIENT, false);
        FoodNutrientResponse fact = new FoodNutrientResponse();
        when(nutrition.getAdminFoodNutrients(food.getId())).thenReturn(List.of(fact));

        var response = service.getAdminById(food.getId());

        assertFalse(response.getIsActive());
        assertEquals(List.of(fact), response.getNutrients());
        assertError(ErrorCode.NOT_FOUND, () -> service.getById(food.getId()));
        verify(nutrition, never()).getFoodNutrients(any());
    }

    @Test
    void softDeleteIsRepeatableAndLeavesAliasesAndReferencesIntact() {
        Food food = existing(FoodType.INGREDIENT, true);
        food.getIncompatibleDietCodes().add("VEGAN");

        service.delete(food.getId());
        service.delete(food.getId());

        assertFalse(food.getIsActive());
        assertEquals(Set.of("VEGAN"), food.getIncompatibleDietCodes());
        verify(foods, times(2)).saveAndFlush(food);
        verify(foods, never()).delete(any(Food.class));
        verify(foods, never()).deleteById(any());
        verifyNoInteractions(aliases, nutrition);
        assertTrue(service.updateStatus(food.getId(), true).getIsActive());
    }

    @Test
    void adminSearchMapsInactiveStatusAndRetainsPaginationValidation() {
        Food food = Food.builder().id(UUID.randomUUID()).name("Inactive").type(FoodType.DISH)
                .isActive(false).safetyReviewed(true).build();
        when(foods.findAll(org.mockito.ArgumentMatchers.<Specification<Food>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(food)));
        var request = new AdminFoodSearchRequest();

        var response = service.searchAdmin(request);

        assertEquals("Inactive", response.getData().getFirst().getName());
        assertFalse(response.getData().getFirst().getIsActive());
        assertTrue(response.getData().getFirst().getSafetyReviewed());
        request.setSize(101);
        assertError(ErrorCode.DATA_INVALID, () -> service.searchAdmin(request));
    }

    @Test
    void missingFoodAndNullStatusHaveBusinessErrors() {
        UUID missing = UUID.randomUUID();
        assertError(ErrorCode.NOT_FOUND, () -> service.getAdminById(missing));
        assertError(ErrorCode.NOT_FOUND, () -> service.update(missing, request("Missing", FoodType.INGREDIENT)));
        assertError(ErrorCode.NOT_FOUND, () -> service.delete(missing));
        assertError(ErrorCode.DATA_INVALID, () -> service.updateStatus(missing, null));
    }

    private Food existing(FoodType type, boolean active) {
        Food food = Food.builder().id(UUID.randomUUID()).name("Existing").normalizedName("existing")
                .type(type).isActive(active).build();
        when(foods.findById(food.getId())).thenReturn(Optional.of(food));
        when(foods.findByIdForUpdate(food.getId())).thenReturn(Optional.of(food));
        return food;
    }

    private AdminFoodRequest request(String name, FoodType type) {
        AdminFoodRequest request = new AdminFoodRequest();
        request.setName(name);
        request.setType(type);
        return request;
    }

    private void assertError(ErrorCode expected, Runnable action) {
        assertEquals(expected, assertThrows(GlobalException.class, action::run).getErrorCode());
    }
}
