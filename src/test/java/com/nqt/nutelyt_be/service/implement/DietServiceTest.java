package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.entity.Diet;
import com.nqt.nutelyt_be.mapper.DietMapper;
import com.nqt.nutelyt_be.model.request.DietRequest;
import com.nqt.nutelyt_be.model.response.DietImportResponse;
import com.nqt.nutelyt_be.repository.DietRepository;
import com.nqt.nutelyt_be.repository.HealthProfileRepository;
import jakarta.validation.Validator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DietServiceTest {
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final DietRepository dietRepository = mock(DietRepository.class);
    private final DietMapper dietMapper = mock(DietMapper.class);
    private final HealthProfileRepository healthProfileRepository = mock(HealthProfileRepository.class);
    private final Validator validator = mock(Validator.class);
    private final DietService service = new DietService(
            dietRepository,
            dietMapper,
            healthProfileRepository,
            validator
    );

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void importsDietRowsUsingSharedCatalogFlow(int sheetNumber) throws IOException {
        MockMultipartFile file = workbookFile(sheetNumber);
        Diet entity = Diet.builder().code("BALANCED").name("Balanced").build();

        when(validator.validate(any(DietRequest.class))).thenReturn(Set.of());
        when(dietRepository.findAllByCodeIn(List.of("BALANCED"))).thenReturn(List.of());
        when(dietMapper.toEntity(any(DietRequest.class))).thenReturn(entity);

        DietImportResponse response = sheetNumber == 1
                ? service.importExcel(file)
                : service.importExcel(file, sheetNumber);

        assertEquals(1, response.getTotalRows());
        assertEquals(1, response.getImportedCount());
        verify(dietRepository).saveAll(List.of(entity));
    }

    private MockMultipartFile workbookFile(int sheetNumber) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (int index = 1; index < sheetNumber; index++) {
                workbook.createSheet("ignored" + index);
            }
            Sheet sheet = workbook.createSheet("diets");
            Row header = sheet.createRow(0);
            String[] headers = {
                    "code", "name", "description", "iconName",
                    "iconFamily", "displayOrder", "color", "isActive"
            };
            for (int index = 0; index < headers.length; index++) {
                header.createCell(index).setCellValue(headers[index]);
            }

            Row data = sheet.createRow(1);
            data.createCell(0).setCellValue("BALANCED");
            data.createCell(1).setCellValue("Balanced");
            data.createCell(2).setCellValue("Balanced nutrition plan");
            data.createCell(3).setCellValue("utensils");
            data.createCell(4).setCellValue("lucide");
            data.createCell(5).setCellValue(1);
            data.createCell(6).setCellValue("#00AA55");
            data.createCell(7).setCellValue(true);

            workbook.write(output);
            return new MockMultipartFile(
                    "file",
                    "diets.xlsx",
                    XLSX_CONTENT_TYPE,
                    output.toByteArray()
            );
        }
    }
}
