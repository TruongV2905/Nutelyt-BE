package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.NutrientComparison;
import com.nqt.nutelyt_be.entity.NutrientRule;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.NutrientRuleMapper;
import com.nqt.nutelyt_be.model.request.NutrientRuleRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.NutrientRuleRepository;
import com.nqt.nutelyt_be.service.interfaces.INutrientRule;
import com.nqt.nutelyt_be.utils.ExcelUtil;
import com.nqt.nutelyt_be.utils.PageUtil;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NutrientRuleService implements INutrientRule {
    private static final List<String> HEADERS = List.of("code", "nutrientCode", "unit",
            "comparison", "referencePerMeal", "conditionCodes", "goalCodes", "penalty", "reference");
    private static final Set<String> SORT_FIELDS = Set.of("code", "nutrientCode", "unit",
            "comparison", "referencePerMeal", "penalty");
    private final NutrientRuleRepository repository;
    private final NutrientRuleMapper mapper;
    private final Validator validator;

    @Override @Transactional
    public NutrientRuleResponse create(NutrientRuleRequest request) {
        validate(request);
        checkDuplicate(request.getCode(), null);
        return save(mapper.toEntity(request));
    }

    @Override
    public NutrientRuleResponse getById(UUID id) {
        return mapper.toResponse(find(id));
    }

    @Override
    public PageResponse<NutrientRuleResponse> getAll(PageRequest request) {
        String sort = request == null ? null : request.getSortBy();
        if (sort == null || sort.isBlank() || "createdAt".equals(sort)) sort = "code";
        if (!SORT_FIELDS.contains(sort)) throw invalid("Invalid nutrient rule sort field");
        return PageResponse.fromPage(repository.findAll(PageUtil.createPageable(request, sort)).map(mapper::toResponse));
    }

    @Override @Transactional
    public NutrientRuleResponse update(UUID id, NutrientRuleRequest request) {
        NutrientRule entity = find(id);
        validate(request);
        checkDuplicate(request.getCode(), id);
        mapper.updateEntity(request, entity);
        return save(entity);
    }

    @Override @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    @Override @Transactional
    public NutrientRuleImportResponse importExcel(MultipartFile file, int sheetNumber) {
        Set<String> codes = new HashSet<>();
        List<NutrientRuleRequest> requests = ExcelUtil.readExcel(file, sheetNumber, HEADERS,
                (row, formatter, headers) -> {
                    Map<String, String> values = new LinkedHashMap<>();
                    HEADERS.forEach(header -> values.put(header, ExcelUtil.getCellValue(row, formatter, headers, header)));
                    if (values.values().stream().allMatch(String::isBlank)) return null;
                    NutrientRuleRequest request = new NutrientRuleRequest();
                    request.setCode(values.get("code"));
                    request.setNutrientCode(values.get("nutrientCode"));
                    request.setUnit(values.get("unit"));
                    request.setReference(values.get("reference"));
                    request.setConditionCodes(parseCodes(values.get("conditionCodes")));
                    request.setGoalCodes(parseCodes(values.get("goalCodes")));
                    try {
                        request.setReferencePerMeal(new BigDecimal(values.get("referencePerMeal")));
                        if (!values.get("comparison").isBlank())
                            request.setComparison(NutrientComparison.valueOf(values.get("comparison")));
                        if (!values.get("penalty").isBlank())
                            request.setPenalty(new BigDecimal(values.get("penalty")).intValueExact());
                    } catch (IllegalArgumentException | ArithmeticException exception) {
                        throw invalid("row " + (row.getRowNum() + 1) + ": invalid comparison, referencePerMeal or penalty");
                    }
                    validate(request);
                    if (!codes.add(request.getCode())) throw conflict("Duplicate rule code in file: " + request.getCode());
                    return request;
                });
        if (requests.isEmpty()) throw invalid("Excel file does not contain any nutrient rules");
        requests.forEach(request -> checkDuplicate(request.getCode(), null));
        try {
            repository.saveAllAndFlush(requests.stream().map(mapper::toEntity).toList());
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Nutrient rule codes conflict with stored data");
        }
        return new NutrientRuleImportResponse(requests.size(), requests.size());
    }

    private Set<String> parseCodes(String value) {
        if (value.isBlank()) return new LinkedHashSet<>();
        return Arrays.stream(value.split("[,;]", -1)).map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private void validate(NutrientRuleRequest request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String fields = violations.stream().map(v -> v.getPropertyPath().toString()).sorted().distinct()
                    .collect(Collectors.joining(", "));
            throw invalid("Invalid nutrient rule fields: " + fields);
        }
    }

    private NutrientRule find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND, "Nutrient rule not found"));
    }

    private NutrientRuleResponse save(NutrientRule entity) {
        try {
            return mapper.toResponse(repository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException exception) {
            throw conflict("Nutrient rule code already exists");
        }
    }

    private void checkDuplicate(String code, UUID id) {
        if (id == null ? repository.existsByCode(code) : repository.existsByCodeAndIdNot(code, id))
            throw conflict("Nutrient rule code already exists: " + code);
    }

    private GlobalException invalid(String message) { return new GlobalException(ErrorCode.DATA_INVALID, message); }
    private GlobalException conflict(String message) { return new GlobalException(ErrorCode.CONFLICT, message); }
}
