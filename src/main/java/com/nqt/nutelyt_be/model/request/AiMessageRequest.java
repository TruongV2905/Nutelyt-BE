package com.nqt.nutelyt_be.model.request;
import com.nqt.nutelyt_be.constant.*;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record AiMessageRequest(
        @NotBlank(message = ErrorCode.Key.DATA_INVALID)
        @Size(max = 2000, message = ErrorCode.Key.DATA_INVALID) String content,
        EatingContext eatingContext, UUID analysisId, UUID recipeId) {
    public AiMessageRequest(String content, EatingContext eatingContext, UUID analysisId) {
        this(content, eatingContext, analysisId, null);
    }

    @AssertTrue(message = ErrorCode.Key.DATA_INVALID)
    public boolean isSelectionValid() {
        return analysisId == null || recipeId == null;
    }
}
