package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.entity.HealthGoal;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.HealthGoalMapper;
import com.nqt.nutelyt_be.model.request.HealthGoalRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.HealthGoalImportResponse;
import com.nqt.nutelyt_be.model.response.HealthGoalResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.repository.HealthGoalRepository;
import com.nqt.nutelyt_be.service.interfaces.IHealthGoal;
import com.nqt.nutelyt_be.utils.ExcelUtil;
import com.nqt.nutelyt_be.utils.PageUtil;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static lombok.AccessLevel.PRIVATE;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = PRIVATE, makeFinal = true)
public class HealthGoalService implements IHealthGoal {
    static final List<String> IMPORT_HEADERS = List.of(
            "code",
            "name",
            "description",
            "iconName",
            "iconFamily",
            "displayOrder",
            "color",
            "isActive"
    );

    HealthGoalRepository healthGoalRepository;
    HealthGoalMapper healthGoalMapper;
    Validator validator;

    @Override
    public HealthGoalResponse create(HealthGoalRequest request) {
        if (healthGoalRepository.existsByCode(request.getCode())) {
            throw new GlobalException(ErrorCode.CONFLICT, "health goal code is already in use");
        }
        HealthGoal entity = healthGoalMapper.toEntity(request);
        entity.setIsActive(request.getIsActive() == null ? Boolean.TRUE : request.getIsActive());
        HealthGoal saved = healthGoalRepository.save(entity);
        return healthGoalMapper.toResponse(saved);
    }

    @Override
    public HealthGoalResponse getById(UUID id) {
        HealthGoal entity = findById(id);
        return healthGoalMapper.toResponse(entity);
    }

    @Override
    public PageResponse<HealthGoalResponse> getAll(PageRequest request) {
        String sortBy = request.getSortBy();
        if (sortBy == null || sortBy.isBlank() || "createdAt".equals(sortBy)) {
            sortBy = "displayOrder";
        }
        Pageable pageable = PageUtil.createPageable(request, sortBy);
        Page<HealthGoalResponse> page = healthGoalRepository.findAll(pageable).map(healthGoalMapper::toResponse);
        return PageResponse.fromPage(page);
    }

    @Override
    public HealthGoalResponse update(UUID id, HealthGoalRequest request) {
        HealthGoal entity = findById(id);
        if (healthGoalRepository.existsByCodeAndIdNot(request.getCode(), id)) {
            throw new GlobalException(ErrorCode.CONFLICT, "health goal code is already in use");
        }
        entity = healthGoalMapper.updateEntity(request, entity);
        entity.setIsActive(request.getIsActive() == null ? entity.getIsActive() : request.getIsActive());
        HealthGoal saved = healthGoalRepository.save(entity);
        return healthGoalMapper.toResponse(saved);
    }

    @Override
    public void delete(UUID id) {
        HealthGoal entity = findById(id);
        healthGoalRepository.delete(entity);
    }

    @Override
    @Transactional
    public HealthGoalImportResponse importExcel(MultipartFile file) {
        List<HealthGoalRequest> requests = readImportFile(file);
        validateCodes(requests);

        List<HealthGoal> entities = requests.stream()
                .map(healthGoalMapper::toEntity)
                .toList();
        healthGoalRepository.saveAll(entities);

        return HealthGoalImportResponse.builder()
                .totalRows(requests.size())
                .importedCount(entities.size())
                .build();
    }

    private HealthGoal findById(UUID id) {
        return healthGoalRepository.findById(id)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "health goal not found"));
    }

    private List<HealthGoalRequest> readImportFile(MultipartFile file) {
        Set<String> fileCodes = new HashSet<>();
        List<HealthGoalRequest> requests = ExcelUtil.readExcel(
                file,
                IMPORT_HEADERS,
                (row, formatter, headerMap) -> {
                    if (isBlankRow(row, formatter, headerMap)) {
                        return null;
                    }

                    int excelRowNumber = row.getRowNum() + 1;
                    HealthGoalRequest request = toRequest(row, formatter, headerMap, excelRowNumber);
                    validateRequest(request, excelRowNumber);

                    String normalizedCode = request.getCode().toLowerCase(Locale.ROOT);
                    if (!fileCodes.add(normalizedCode)) {
                        throw new GlobalException(
                                ErrorCode.CONFLICT,
                                "row " + excelRowNumber + ": duplicate health goal code " + request.getCode()
                        );
                    }
                    return request;
                }
        );
        if (requests.isEmpty()) {
            throw invalidFile("Excel file does not contain any health goal data");
        }
        return requests;
    }

    private HealthGoalRequest toRequest(
            Row row,
            DataFormatter formatter,
            Map<String, Integer> headerMap,
            int excelRowNumber
    ) {
        String activeText = cellText(row, formatter, headerMap, "isActive");
        return HealthGoalRequest.builder()
                .code(cellText(row, formatter, headerMap, "code"))
                .name(cellText(row, formatter, headerMap, "name"))
                .description(nullableCellText(row, formatter, headerMap, "description"))
                .iconName(nullableCellText(row, formatter, headerMap, "iconName"))
                .iconFamily(nullableCellText(row, formatter, headerMap, "iconFamily"))
                .displayOrder(parseDisplayOrder(
                        cellText(row, formatter, headerMap, "displayOrder"),
                        excelRowNumber
                ))
                .color(nullableCellText(row, formatter, headerMap, "color"))
                .isActive(parseIsActive(activeText, excelRowNumber))
                .build();
    }

    private Integer parseDisplayOrder(String value, int excelRowNumber) {
        if (value.isBlank()) {
            return null;
        }

        try {
            return new BigDecimal(value).intValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw invalidFile("row " + excelRowNumber + ": displayOrder must be an integer");
        }
    }

    private Boolean parseIsActive(String value, int excelRowNumber) {
        if (value.isBlank()) {
            return Boolean.TRUE;
        }

        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "1", "yes" -> Boolean.TRUE;
            case "false", "0", "no" -> Boolean.FALSE;
            default -> throw invalidFile("row " + excelRowNumber + ": isActive must be true or false");
        };
    }

    private void validateRequest(HealthGoalRequest request, int excelRowNumber) {
        Set<ConstraintViolation<HealthGoalRequest>> violations = validator.validate(request);
        if (violations.isEmpty()) {
            return;
        }

        String details = violations.stream()
                .sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .map(violation -> violation.getPropertyPath() + ": " + validationMessage(violation.getMessage()))
                .collect(Collectors.joining(", "));
        throw invalidFile("row " + excelRowNumber + ": " + details);
    }

    private void validateCodes(List<HealthGoalRequest> requests) {
        List<String> codes = requests.stream()
                .map(HealthGoalRequest::getCode)
                .toList();
        List<String> existingCodes = healthGoalRepository.findAllByCodeIn(codes).stream()
                .map(HealthGoal::getCode)
                .sorted()
                .toList();

        if (!existingCodes.isEmpty()) {
            throw new GlobalException(
                    ErrorCode.CONFLICT,
                    "health goal codes already exist: " + String.join(", ", existingCodes)
            );
        }
    }

    private boolean isBlankRow(
            Row row,
            DataFormatter formatter,
            Map<String, Integer> headerMap
    ) {
        for (String header : IMPORT_HEADERS) {
            if (!cellText(row, formatter, headerMap, header).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String cellText(
            Row row,
            DataFormatter formatter,
            Map<String, Integer> headerMap,
            String header
    ) {
        return ExcelUtil.getCellValue(row, formatter, headerMap, header);
    }

    private String nullableCellText(
            Row row,
            DataFormatter formatter,
            Map<String, Integer> headerMap,
            String header
    ) {
        String value = cellText(row, formatter, headerMap, header);
        return value.isBlank() ? null : value;
    }

    private String validationMessage(String errorCodeKey) {
        try {
            return ErrorCode.valueOf(errorCodeKey).getMessage();
        } catch (IllegalArgumentException | NullPointerException exception) {
            return ErrorCode.VALIDATION_ERROR.getMessage();
        }
    }

    private GlobalException invalidFile(String message) {
        return new GlobalException(ErrorCode.DATA_INVALID, message);
    }
}
