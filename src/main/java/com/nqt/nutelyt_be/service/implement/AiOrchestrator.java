package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.AiStatus;
import com.nqt.nutelyt_be.entity.AiGenerationLog;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.AiGenerationLogRepository;
import com.nqt.nutelyt_be.service.interfaces.IAiProvider;
import com.nqt.nutelyt_be.utils.AiDraftValidator;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class AiOrchestrator {
    public static final String PROMPT_VERSION = "nutelyt-assistant-v2";
    private final IAiProvider provider;
    private final AiGenerationLogRepository logs;
    private final NutritionSnapshotCodec codec;
    private final String prompt;

    public AiOrchestrator(IAiProvider provider, AiGenerationLogRepository logs, NutritionSnapshotCodec codec)
            throws java.io.IOException {
        this.provider = provider; this.logs = logs; this.codec = codec;
        this.prompt = new ClassPathResource("prompts/" + PROMPT_VERSION + ".txt").getContentAsString(StandardCharsets.UTF_8);
    }

    public Generation generate(UUID userId, String feature, Object context) {
        long start = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        AiDraft draft = null;
        String failure = null;
        try {
            draft = provider.generate(prompt, codec.write(Map.of("task", feature, "context", context)));
            if (!AiDraftValidator.isValid(draft)
                    || (!"ADJUST_RECIPE".equals(feature) && !draft.changes().isEmpty()))
                throw new GeminiAiProvider.AiUnavailable("INVALID_OUTPUT");
            List<String> prose = new ArrayList<>(draft.suggestions());
            prose.add(draft.summary()); prose.add(draft.followUp());
            for (String text : prose) {
                if (text == null || text.codePoints().anyMatch(Character::isDigit))
                    throw new GeminiAiProvider.AiUnavailable("UNVERIFIED_NUMERIC_CLAIM");
                String lower = text.toLowerCase(Locale.ROOT);
                if (List.of("cấm ăn", "không được ăn", "chắc chắn an toàn", "chữa bệnh", "bắt buộc")
                        .stream().anyMatch(lower::contains))
                    throw new GeminiAiProvider.AiUnavailable("UNSUPPORTED_CLAIM");
            }
        } catch (RuntimeException ex) {
            failure = ex instanceof GeminiAiProvider.AiUnavailable ? ex.getMessage() : "GENERATION_FAILED";
            draft = null;
        }
        AiStatus status = draft == null ? AiStatus.UNAVAILABLE : AiStatus.AVAILABLE;
        Instant generatedAt = Instant.now();
        AiResult result = new AiResult(status, draft == null ? null : draft.summary(),
                draft == null ? List.of() : List.copyOf(draft.suggestions()),
                draft == null ? null : draft.followUp(), "GEMINI", provider.model(), PROMPT_VERSION, generatedAt);
        logs.save(AiGenerationLog.builder().userId(userId).requestId(requestId).feature(feature)
                .provider("GEMINI").model(provider.model()).promptVersion(PROMPT_VERSION)
                .status(status.name()).latencyMs((System.nanoTime() - start) / 1_000_000)
                .tokenCount(draft == null ? null : draft.tokenCount()).failureCode(failure).build());
        return new Generation(result, draft == null ? List.of() : draft.changes());
    }
    public record Generation(AiResult result, List<AiDraft.IngredientChange> changes) {}
}
