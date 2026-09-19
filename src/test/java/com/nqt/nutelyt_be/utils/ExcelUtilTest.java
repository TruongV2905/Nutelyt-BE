package com.nqt.nutelyt_be.utils;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExcelUtilTest {
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Test
    void readsOnlySelectedSheetAndDefaultsToFirst() throws IOException {
        MockMultipartFile file = workbookFile(workbook -> {
            for (int number = 1; number <= 2; number++) {
                Sheet sheet = workbook.createSheet("sheet" + number);
                sheet.createRow(0).createCell(0).setCellValue("code");
                sheet.createRow(1).createCell(0).setCellValue("CODE_" + number);
            }
        });
        assertEquals(List.of("CODE_2"), ExcelUtil.readExcel(file, 2, List.of("code"),
                (row, formatter, headers) -> ExcelUtil.getCellValue(row, formatter, headers, "code")));
        assertEquals(List.of("CODE_1"), ExcelUtil.readExcel(file, List.of("code"),
                (row, formatter, headers) -> ExcelUtil.getCellValue(row, formatter, headers, "code")));
        for (int invalid : new int[]{-1, 0, 3}) {
            GlobalException error = assertThrows(GlobalException.class,
                    () -> ExcelUtil.readExcel(file, invalid, List.of("code"), (row, formatter, headers) -> null));
            assertEquals(ErrorCode.DATA_INVALID, error.getErrorCode());
        }
    }

    @Test
    void validatesHeadersOnSelectedSheet() throws IOException {
        MockMultipartFile file = workbookFile(workbook -> {
            workbook.createSheet("first").createRow(0).createCell(0).setCellValue("code");
            workbook.createSheet("second").createRow(0).createCell(0).setCellValue("wrong");
        });
        GlobalException error = assertThrows(GlobalException.class,
                () -> ExcelUtil.readExcel(file, 2, List.of("code"), (row, formatter, headers) -> null));
        assertEquals("Missing Excel headers: code", error.getMessage());
    }

    @Test
    void readsRowsByNormalizedHeaderAndEvaluatesFormula() throws IOException {
        MockMultipartFile file = workbookFile(workbook -> {
            Sheet sheet = workbook.createSheet("health-goals");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Display Order");
            header.createCell(1).setCellValue("Code");

            Row data = sheet.createRow(1);
            data.createCell(0).setCellFormula("1+2");
            data.createCell(1).setCellValue("GAIN_MUSCLE");
        });

        List<String> values = ExcelUtil.readExcel(
                file,
                List.of("code", "displayOrder"),
                (row, formatter, headers) -> ExcelUtil.getCellValue(row, formatter, headers, "code")
                        + ":"
                        + ExcelUtil.getCellValue(row, formatter, headers, "display_order")
        );

        assertEquals(List.of("GAIN_MUSCLE:3"), values);
    }

    @Test
    void rejectsFileWithMissingRequiredHeader() throws IOException {
        MockMultipartFile file = workbookFile(workbook -> {
            Sheet sheet = workbook.createSheet("health-goals");
            sheet.createRow(0).createCell(0).setCellValue("code");
        });

        GlobalException exception = assertThrows(
                GlobalException.class,
                () -> ExcelUtil.readExcel(file, List.of("code", "name"), (row, formatter, headers) -> null)
        );

        assertEquals(ErrorCode.DATA_INVALID, exception.getErrorCode());
        assertEquals("Missing Excel headers: name", exception.getMessage());
    }

    @Test
    void rejectsUnsupportedFileExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "health-goals.csv",
                "text/csv",
                "code,name".getBytes()
        );

        GlobalException exception = assertThrows(
                GlobalException.class,
                () -> ExcelUtil.readExcel(file, (row, formatter, headers) -> null)
        );

        assertEquals(ErrorCode.DATA_INVALID, exception.getErrorCode());
        assertEquals("Only .xlsx and .xls files are supported", exception.getMessage());
    }

    private MockMultipartFile workbookFile(WorkbookConfigurer configurer) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            configurer.configure(workbook);
            workbook.write(output);
            return new MockMultipartFile(
                    "file",
                    "health-goals.xlsx",
                    XLSX_CONTENT_TYPE,
                    output.toByteArray()
            );
        }
    }

    @FunctionalInterface
    private interface WorkbookConfigurer {
        void configure(Workbook workbook);
    }
}
