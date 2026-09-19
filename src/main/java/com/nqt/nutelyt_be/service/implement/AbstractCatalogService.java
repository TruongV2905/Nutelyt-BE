package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.entity.CatalogItem;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.CatalogItemRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.CatalogItemResponse;
import com.nqt.nutelyt_be.model.response.PageResponse;
import com.nqt.nutelyt_be.repository.CatalogItemRepository;
import com.nqt.nutelyt_be.utils.ExcelUtil;
import com.nqt.nutelyt_be.utils.PageUtil;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

public abstract class AbstractCatalogService<
        E extends CatalogItem,
        Q extends CatalogItemRequest,
        S extends CatalogItemResponse
        > {
    private static final List<String> IMPORT_HEADERS = List.of(
            "code",
            "name",
            "description",
            "iconName",
            "iconFamily",
            "displayOrder",
            "color",
            "isActive"
    );
    private static final Set<String> SORT_FIELDS = Set.of(
            "code",
            "name",
            "displayOrder",
            "color",
            "isActive"
    );

    private final CatalogItemRepository<E> repository;
    private final Validator validator;

    protected AbstractCatalogService(CatalogItemRepository<E> repository, Validator validator) {
        this.repository = repository;
        this.validator = validator;
    }

    @Transactional
    public S create(Q request) {
        if (repository.existsByCode(request.getCode())) {
            throw conflict(catalogName() + " code is already in use");
        }

        E entity = toEntity(request);
        entity.setIsActive(request.getIsActive() == null ? Boolean.TRUE : request.getIsActive());
        return toResponse(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public S getById(UUID id) {
        return toResponse(findById(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<S> getAll(PageRequest request) {
        String sortBy = request == null ? null : request.getSortBy();
        if (sortBy == null || sortBy.isBlank() || "createdAt".equals(sortBy)) {
            sortBy = "displayOrder";
        }
        if (!SORT_FIELDS.contains(sortBy)) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "Invalid sort field: " + sortBy);
        }

        Pageable pageable = PageUtil.createPageable(request, sortBy);
        Page<S> page = repository.findAll(pageable).map(this::toResponse);
        return PageResponse.fromPage(page);
    }

    @Transactional(readOnly = true)
    public List<S> getActive() {
        return repository.findAllByIsActiveTrueOrderByDisplayOrderAscNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public S update(UUID id, Q request) {
        E entity = findById(id);
        if (repository.existsByCodeAndIdNot(request.getCode(), id)) {
            throw conflict(catalogName() + " code is already in use");
        }

        E updated = updateEntity(request, entity);
        if (request.getIsActive() != null) {
            updated.setIsActive(request.getIsActive());
        }
        return toResponse(repository.save(updated));
    }

    @Transactional
    public S updateStatus(UUID id, boolean active) {
        E entity = findById(id);
        entity.setIsActive(active);
        return toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        E entity = findById(id);
        if (isInUse(id)) {
            throw conflict(catalogName() + " is assigned to one or more health profiles");
        }
        repository.delete(entity);
    }

    protected ImportResult importCatalog(MultipartFile file, int sheetNumber) {
        List<Q> requests = readImportFile(file, sheetNumber);
        validateExistingCodes(requests);

        List<E> entities = requests.stream()
                .map(this::toEntity)
                .toList();
        repository.saveAll(entities);
        return new ImportResult(requests.size(), entities.size());
    }

    protected E findActiveById(UUID id) {
        return repository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new GlobalException(
                        ErrorCode.DATA_INVALID,
                        catalogName() + " is invalid or inactive"
                ));
    }

    protected abstract String catalogName();

    protected abstract Q newRequest();

    protected abstract E toEntity(Q request);

    protected abstract S toResponse(E entity);

    protected abstract E updateEntity(Q request, E entity);

    protected abstract boolean isInUse(UUID id);

    private E findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, catalogName() + " not found"));
    }

    private List<Q> readImportFile(MultipartFile file, int sheetNumber) {
        Set<String> fileCodes = new HashSet<>();
        List<Q> requests = ExcelUtil.readExcel(
                file,
                sheetNumber,
                IMPORT_HEADERS,
                (row, formatter, headerMap) -> {
                    if (isBlankRow(row, formatter, headerMap)) {
                        return null;
                    }

                    int excelRowNumber = row.getRowNum() + 1;
                    Q request = toRequest(row, formatter, headerMap, excelRowNumber);
                    validateRequest(request, excelRowNumber);

                    String normalizedCode = request.getCode().toLowerCase(Locale.ROOT);
                    if (!fileCodes.add(normalizedCode)) {
                        throw conflict(
                                "row " + excelRowNumber + ": duplicate "
                                        + catalogName() + " code " + request.getCode()
                        );
                    }
                    return request;
                }
        );

        if (requests.isEmpty()) {
            throw invalidFile("Excel file does not contain any " + catalogName() + " data");
        }
        return requests;
    }

    private Q toRequest(
            Row row,
            DataFormatter formatter,
            Map<String, Integer> headerMap,
            int excelRowNumber
    ) {
        Q request = newRequest();
        request.setCode(cellText(row, formatter, headerMap, "code"));
        request.setName(cellText(row, formatter, headerMap, "name"));
        request.setDescription(nullableCellText(row, formatter, headerMap, "description"));
        request.setIconName(nullableCellText(row, formatter, headerMap, "iconName"));
        request.setIconFamily(nullableCellText(row, formatter, headerMap, "iconFamily"));
        request.setDisplayOrder(parseDisplayOrder(
                cellText(row, formatter, headerMap, "displayOrder"),
                excelRowNumber
        ));
        request.setColor(nullableCellText(row, formatter, headerMap, "color"));
        request.setIsActive(parseIsActive(
                cellText(row, formatter, headerMap, "isActive"),
                excelRowNumber
        ));
        return request;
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

    private void validateRequest(Q request, int excelRowNumber) {
        Set<ConstraintViolation<Q>> violations = validator.validate(request);
        if (violations.isEmpty()) {
            return;
        }

        String details = violations.stream()
                .sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .map(violation -> violation.getPropertyPath() + ": " + validationMessage(violation.getMessage()))
                .collect(Collectors.joining(", "));
        throw invalidFile("row " + excelRowNumber + ": " + details);
    }

    private void validateExistingCodes(List<Q> requests) {
        List<String> codes = requests.stream()
                .map(CatalogItemRequest::getCode)
                .toList();
        List<String> existingCodes = repository.findAllByCodeIn(codes).stream()
                .map(CatalogItem::getCode)
                .sorted()
                .toList();
        if (!existingCodes.isEmpty()) {
            throw conflict(catalogName() + " codes already exist: " + String.join(", ", existingCodes));
        }
    }

    private boolean isBlankRow(Row row, DataFormatter formatter, Map<String, Integer> headerMap) {
        return IMPORT_HEADERS.stream()
                .allMatch(header -> cellText(row, formatter, headerMap, header).isBlank());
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

    private GlobalException conflict(String message) {
        return new GlobalException(ErrorCode.CONFLICT, message);
    }

    protected record ImportResult(int totalRows, int importedCount) {
    }
}
