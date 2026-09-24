package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.FoodNutrientsRequest;
import com.nqt.nutelyt_be.model.request.NutrientRequest;
import com.nqt.nutelyt_be.model.request.UnitRequest;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.NutrientRepository;
import com.nqt.nutelyt_be.repository.UnitRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import org.junit.jupiter.api.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AdminNutritionIntegrationTest {
    private AnnotationConfigApplicationContext context;
    private INutrition nutrition;
    private TransactionTemplate transaction;
    private UUID foodId;
    private UUID gramId;
    private UUID proteinId;

    @BeforeEach
    void setup() {
        context = new AnnotationConfigApplicationContext(AiMealFlowIntegrationTest.Config.class);
        nutrition = context.getBean(INutrition.class);
        transaction = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
        foodId = transaction.execute(status -> context.getBean(FoodRepository.class).saveAndFlush(
                Food.builder().name("Đậu").normalizedName("đậu").type(FoodType.INGREDIENT).build()).getId());
        gramId = nutrition.createUnit(new UnitRequest("GRAM", "Gram", "g")).getId();
        proteinId = nutrition.createNutrient(new NutrientRequest("PROTEIN", "Protein", "g", null)).id();
    }

    @AfterEach
    void close() { context.close(); }

    @Test
    void replacesExistingFactsWithoutDuplicateKeysAndFeedsRecipeCalculation() {
        nutrition.replaceFoodNutrients(foodId, facts(proteinId, "10"));
        nutrition.replaceFoodNutrients(foodId, facts(proteinId, "20"));
        var response = nutrition.getFoodNutrients(foodId);
        assertEquals(1, response.size());
        assertEquals(new BigDecimal("20.0000"), response.getFirst().getAmount());
        var calculated = transaction.execute(status -> nutrition.calculateRecipe(List.of(
                RecipeIngredient.builder().food(context.getBean(FoodRepository.class).findById(foodId).orElseThrow())
                        .unit(context.getBean(UnitRepository.class).findById(gramId).orElseThrow())
                        .quantity(new BigDecimal("200")).build()), 2));
        assertNotNull(calculated);
        assertEquals(new BigDecimal("40.0000"), calculated.getNutrients().getFirst().getTotalAmount());
        assertEquals(new BigDecimal("20.0000"), calculated.getNutrients().getFirst().getPerServingAmount());
        assertTrue(nutrition.replaceFoodNutrients(foodId, new FoodNutrientsRequest(List.of())).isEmpty());
        assertTrue(nutrition.getFoodNutrients(foodId).isEmpty());
    }

    @Test
    void invalidReferenceOrDuplicateFactLeavesPreviouslySavedFactsUnchanged() {
        nutrition.replaceFoodNutrients(foodId, facts(proteinId, "10"));
        var good = fact(proteinId, "99");
        assertCode(ErrorCode.DATA_INVALID, () -> nutrition.replaceFoodNutrients(foodId,
                new FoodNutrientsRequest(List.of(good, fact(UUID.randomUUID(), "5")))));
        assertCode(ErrorCode.DATA_INVALID, () -> nutrition.replaceFoodNutrients(foodId,
                new FoodNutrientsRequest(List.of(good, good))));
        assertCode(ErrorCode.DATA_INVALID, () -> nutrition.replaceFoodNutrients(foodId,
                new FoodNutrientsRequest(List.of(new FoodNutrientsRequest.Fact(proteinId, BigDecimal.ONE,
                        new BigDecimal("100"), UUID.randomUUID())))));
        assertEquals(new BigDecimal("10.0000"), nutrition.getFoodNutrients(foodId).getFirst().getAmount());
        assertCode(ErrorCode.NOT_FOUND, () -> nutrition.replaceFoodNutrients(UUID.randomUUID(), facts(proteinId, "10")));
    }

    @Test
    void adminCanRepairInactiveFoodsAndSeeFactsHiddenFromPublicReads() {
        nutrition.replaceFoodNutrients(foodId, facts(proteinId, "10"));
        transaction.executeWithoutResult(status -> context.getBean(FoodRepository.class)
                .findById(foodId).orElseThrow().setIsActive(false));
        assertTrue(nutrition.getFoodNutrients(foodId).isEmpty());
        assertEquals(1, nutrition.getAdminFoodNutrients(foodId).size());
        assertEquals(new BigDecimal("15.0000"), nutrition.replaceFoodNutrients(foodId,
                facts(proteinId, "15")).getFirst().getAmount());
    }

    @Test
    void rejectsInactiveReferencesAndConflictingDefinitions() {
        assertCode(ErrorCode.CONFLICT, () -> nutrition.createUnit(new UnitRequest("GRAM", "Other", "gr")));
        assertCode(ErrorCode.CONFLICT, () -> nutrition.createNutrient(new NutrientRequest("PROTEIN", "Other", "g", null)));
        assertCode(ErrorCode.DATA_INVALID, () -> nutrition.createNutrient(new NutrientRequest("SODIUM", "Sodium", "g", null)));
        transaction.executeWithoutResult(status -> context.getBean(NutrientRepository.class)
                .findById(proteinId).orElseThrow().setIsActive(false));
        assertCode(ErrorCode.DATA_INVALID, () -> nutrition.replaceFoodNutrients(foodId, facts(proteinId, "10")));
        assertTrue(nutrition.getNutrients().isEmpty());
        transaction.executeWithoutResult(status -> {
            context.getBean(NutrientRepository.class).findById(proteinId).orElseThrow().setIsActive(true);
            context.getBean(UnitRepository.class).findById(gramId).orElseThrow().setIsActive(false);
        });
        assertCode(ErrorCode.DATA_INVALID, () -> nutrition.replaceFoodNutrients(foodId, facts(proteinId, "10")));
        assertTrue(nutrition.getUnits().isEmpty());
    }

    @Test
    void importsUnitsAndNutrientsFromExcelAtomically() throws Exception {
        var unitResult = nutrition.importUnits(excel("units.xlsx",
                new String[]{"code", "name", "symbol"},
                new String[][]{{"KILOGRAM", "Kilogram", "kg"}, {"LITER", "Liter", "l"}}), 1);
        assertEquals(2, unitResult.totalRows());
        assertEquals(2, unitResult.importedCount());

        var nutrientResult = nutrition.importNutrients(excel("nutrients.xlsx",
                new String[]{"code", "name", "unit", "description"},
                new String[][]{{"ENERGY", "Energy", "kcal", "Energy content"},
                        {"FIBER", "Fiber", "g", ""}}), 1);
        assertEquals(2, nutrientResult.importedCount());
        assertTrue(context.getBean(UnitRepository.class).findByCode("KILOGRAM").isPresent());
        assertTrue(context.getBean(NutrientRepository.class).existsByCode("ENERGY"));

        var duplicate = excel("duplicate.xlsx", new String[]{"code", "name", "symbol"},
                new String[][]{{"CUP", "Cup", "cup"}, {"CUP", "Other cup", "c"}});
        assertCode(ErrorCode.CONFLICT, () -> nutrition.importUnits(duplicate, 1));
        assertTrue(context.getBean(UnitRepository.class).findByCode("CUP").isEmpty());
    }

    private MockMultipartFile excel(String filename, String[] headers, String[][] rows) throws Exception {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("data");
            var headerRow = sheet.createRow(0);
            for (int column = 0; column < headers.length; column++)
                headerRow.createCell(column).setCellValue(headers[column]);
            for (int rowIndex = 0; rowIndex < rows.length; rowIndex++) {
                var row = sheet.createRow(rowIndex + 1);
                for (int column = 0; column < rows[rowIndex].length; column++)
                    row.createCell(column).setCellValue(rows[rowIndex][column]);
            }
            workbook.write(output);
            return new MockMultipartFile("file", filename,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());
        }
    }

    private FoodNutrientsRequest facts(UUID nutrientId, String amount) {
        return new FoodNutrientsRequest(List.of(fact(nutrientId, amount)));
    }

    private FoodNutrientsRequest.Fact fact(UUID nutrientId, String amount) {
        return new FoodNutrientsRequest.Fact(nutrientId, new BigDecimal(amount), new BigDecimal("100"), gramId);
    }

    private void assertCode(ErrorCode expected, org.junit.jupiter.api.function.Executable action) {
        assertEquals(expected, assertThrows(GlobalException.class, action).getErrorCode());
    }
}
