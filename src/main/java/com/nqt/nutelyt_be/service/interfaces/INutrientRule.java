package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.request.NutrientRuleRequest;
import com.nqt.nutelyt_be.model.request.PageRequest;
import com.nqt.nutelyt_be.model.response.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

public interface INutrientRule {
    NutrientRuleResponse create(NutrientRuleRequest request);
    NutrientRuleResponse getById(UUID id);
    PageResponse<NutrientRuleResponse> getAll(PageRequest request);
    NutrientRuleResponse update(UUID id, NutrientRuleRequest request);
    void delete(UUID id);
    NutrientRuleImportResponse importExcel(MultipartFile file, int sheetNumber);
}
