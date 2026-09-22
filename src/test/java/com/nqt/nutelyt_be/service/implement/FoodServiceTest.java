package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodAlias;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.FoodMapper;
import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.response.FoodDetailResponse;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.AllergyRepository;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import com.nqt.nutelyt_be.model.response.FoodNutrientResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FoodServiceTest {
    private final FoodRepository foods = mock(FoodRepository.class);
    private final FoodAliasRepository aliases = mock(FoodAliasRepository.class);
    private final FoodMapper mapper = mock(FoodMapper.class);
    private final INutrition nutrition = mock(INutrition.class);
    private final FoodService service = new FoodService(foods, aliases, mapper, new FoodNameNormalizer(), nutrition,
            mock(AllergyRepository.class), mock(DietRepository.class));

    @Test
    void detailIncludesOrderedAliases() {
        UUID id = UUID.randomUUID();
        Food food = Food.builder().id(id).name("Muối").normalizedName("muoi").build();
        FoodDetailResponse response = new FoodDetailResponse();
        when(foods.findByIdAndIsActiveTrue(id)).thenReturn(Optional.of(food));
        when(mapper.toDetail(food)).thenReturn(response);
        FoodNutrientResponse nutrient = new FoodNutrientResponse();
        when(nutrition.getFoodNutrients(id)).thenReturn(List.of(nutrient));
        when(aliases.findAllByFoodIdOrderByAliasAsc(id)).thenReturn(List.of(
                FoodAlias.builder().food(food).alias("Salt").normalizedAlias("salt").build(),
                FoodAlias.builder().food(food).alias("muối biển").normalizedAlias("muối biển").build()
        ));

        FoodDetailResponse result = service.getById(id);

        assertEquals(List.of("Salt", "muối biển"), result.getAliases());
        assertEquals(List.of(nutrient), result.getNutrients());
    }

    @Test
    void duplicateActiveBarcodeIsRejectedInsteadOfChoosingRandomFood() {
        when(foods.findAllByBarcodeAndIsActiveTrue("8930001"))
                .thenReturn(List.of(Food.builder().build(), Food.builder().build()));

        assertThrows(GlobalException.class, () -> service.getByBarcode("8930001"));
        verifyNoInteractions(mapper, aliases);
    }

    @Test
    void searchRejectsUnsafePageSizeAndSortField() {
        FoodSearchRequest request = new FoodSearchRequest();
        request.setSize(101);
        assertThrows(GlobalException.class, () -> service.search(request));

        request.setSize(10);
        request.setSortBy("sourceExternalId");
        assertThrows(GlobalException.class, () -> service.search(request));
        verifyNoInteractions(foods);
    }
}
