package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.repository.NutrientRuleRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrientRule;
import jakarta.validation.Validation;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockMultipartFile;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NutrientRuleServiceTest {
    private AnnotationConfigApplicationContext context;
    private INutrientRule service;
    private NutrientRuleRepository repository;
    private static final String[] HEADERS = {"code", "nutrientCode", "unit", "comparison",
            "referencePerMeal", "conditionCodes", "goalCodes", "penalty", "reference"};

    @Configuration
    @Import({AiMealFlowIntegrationTest.Config.class, NutrientRuleService.class})
    static class Config {
        @Bean(destroyMethod = "close") jakarta.validation.ValidatorFactory validatorFactory() {
            return Validation.buildDefaultValidatorFactory();
        }
        @Bean jakarta.validation.Validator validator(jakarta.validation.ValidatorFactory factory) {
            return factory.getValidator();
        }
    }

    @BeforeEach void setup() {
        context = new AnnotationConfigApplicationContext(Config.class);
        service = context.getBean(INutrientRule.class);
        repository = context.getBean(NutrientRuleRepository.class);
    }
    @AfterEach void close() { context.close(); }

    @Test void crudPersistsCollectionsAndReplacementClearsThem() {
        var request = request("TEST_RULE");
        request.setConditionCodes(Set.of("CONDITION_A", "CONDITION_B"));
        request.setGoalCodes(Set.of("GOAL_A"));
        var created = service.create(request);
        assertNotNull(created.getId());
        assertEquals(request.getConditionCodes(), service.getById(created.getId()).getConditionCodes());
        assertEquals(Set.of("GOAL_A"), service.getById(created.getId()).getGoalCodes());
        assertEquals(1, repository.count());
        service.getAll(new PageRequest());
        var replacement = request("RENAMED");
        replacement.setComparison(NutrientComparison.BELOW);
        replacement.setReferencePerMeal(new BigDecimal("30.1234"));
        var updated = service.update(created.getId(), replacement);
        assertEquals(created.getId(), updated.getId());
        assertTrue(updated.getGoalCodes().isEmpty());
        assertTrue(service.getById(created.getId()).getConditionCodes().isEmpty());
        assertEquals(new BigDecimal("30.1234"), service.getById(created.getId()).getReferencePerMeal());
        service.delete(created.getId());
        assertEquals(0, repository.count());
        assertCode(ErrorCode.NOT_FOUND, () -> service.getById(created.getId()));
    }

    @Test void duplicatesAndInvalidValuesDoNotWriteData() {
        var first = service.create(request("FIRST"));
        var second = service.create(request("SECOND"));
        assertCode(ErrorCode.CONFLICT, () -> service.create(request("FIRST")));
        assertCode(ErrorCode.CONFLICT, () -> service.update(second.getId(), request("FIRST")));
        assertEquals("SECOND", service.getById(second.getId()).getCode());
        assertDoesNotThrow(() -> service.update(first.getId(), request("FIRST")));
        var invalid = request("INVALID");
        invalid.setPenalty(101);
        assertCode(ErrorCode.DATA_INVALID, () -> service.create(invalid));
        assertCode(ErrorCode.NOT_FOUND, () -> service.delete(UUID.randomUUID()));
        var page = new PageRequest();
        page.setSortBy("badField");
        assertCode(ErrorCode.DATA_INVALID, () -> service.getAll(page));
        assertEquals(2, repository.count());
    }

    @Test void excelUsesSelectedSheetDefaultsAndDelimitedCodes() throws Exception {
        var file = excel(List.<String[]>of(new String[]{"IMPORTED", "PROTEIN", "g", "", "25",
                "CONDITION_A; CONDITION_B", "GOAL_A,GOAL_B", "", "Test reference"}), true);
        var result = service.importExcel(file, 2);
        assertEquals(1, result.importedCount());
        assertEquals(1, result.totalRows());
        var saved = service.getById(repository.findAll().getFirst().getId());
        assertEquals(NutrientComparison.ABOVE, saved.getComparison());
        assertEquals(15, saved.getPenalty());
        assertEquals(Set.of("CONDITION_A", "CONDITION_B"), saved.getConditionCodes());
        assertEquals(Set.of("GOAL_A", "GOAL_B"), saved.getGoalCodes());
    }

    @Test void invalidOrDuplicateImportRollsBackEntireFile() throws Exception {
        String[] valid = {"VALID", "PROTEIN", "g", "BELOW", "25", "", "", "15", "Test reference"};
        String[] invalid = valid.clone(); invalid[0] = "INVALID"; invalid[7] = "101";
        var invalidFile = excel(List.of(valid, invalid), false);
        assertCode(ErrorCode.DATA_INVALID, () -> service.importExcel(invalidFile, 1));
        assertEquals(0, repository.count());
        var duplicateFile = excel(List.of(valid, valid), false);
        assertCode(ErrorCode.CONFLICT, () -> service.importExcel(duplicateFile, 1));
        assertEquals(0, repository.count());
        service.create(request("EXISTING"));
        String[] existing = valid.clone(); existing[0] = "EXISTING";
        var existingFile = excel(List.of(valid, existing), false);
        assertCode(ErrorCode.CONFLICT, () -> service.importExcel(existingFile, 1));
        assertEquals(1, repository.count());
        var emptyFile = excel(List.of(), false);
        assertCode(ErrorCode.DATA_INVALID, () -> service.importExcel(emptyFile, 1));
        assertCode(ErrorCode.DATA_INVALID, () -> service.importExcel(existingFile, 0));
        assertCode(ErrorCode.DATA_INVALID, () -> service.importExcel(existingFile, 2));
    }

    private NutrientRuleRequest request(String code) {
        var request = new NutrientRuleRequest();
        request.setCode(code); request.setNutrientCode("PROTEIN"); request.setUnit("g");
        request.setReferencePerMeal(new BigDecimal("25")); request.setReference("Synthetic test reference");
        return request;
    }

    private MockMultipartFile excel(List<String[]> rows, boolean secondSheet) throws Exception {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            if (secondSheet) workbook.createSheet("Ignored");
            var sheet = workbook.createSheet("Rules");
            var header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) header.createCell(i).setCellValue(HEADERS[i]);
            for (int i = 0; i < rows.size(); i++) {
                var row = sheet.createRow(i + 1);
                for (int j = 0; j < rows.get(i).length; j++) row.createCell(j).setCellValue(rows.get(i)[j]);
            }
            workbook.write(output);
            return new MockMultipartFile("file", "rules.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());
        }
    }

    private void assertCode(ErrorCode code, org.junit.jupiter.api.function.Executable action) {
        assertEquals(code, assertThrows(GlobalException.class, action).getErrorCode());
    }
}
