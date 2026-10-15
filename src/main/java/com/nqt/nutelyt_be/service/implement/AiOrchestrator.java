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
    public static final String EATING_OUT_LOCALIZER_PROMPT_VERSION = "eating-out-draft-localizer-v1";
    private final IAiProvider provider;
    private final AiGenerationLogRepository logs;
    private final NutritionSnapshotCodec codec;
    private final String prompt;
    private final String eatingOutLocalizerPrompt;

    public AiOrchestrator(IAiProvider provider, AiGenerationLogRepository logs, NutritionSnapshotCodec codec)
            throws java.io.IOException {
        this.provider = provider; this.logs = logs; this.codec = codec;
        this.prompt = new ClassPathResource("prompts/" + PROMPT_VERSION + ".txt").getContentAsString(StandardCharsets.UTF_8);
        this.eatingOutLocalizerPrompt = new ClassPathResource(
                "prompts/" + EATING_OUT_LOCALIZER_PROMPT_VERSION + ".txt")
                .getContentAsString(StandardCharsets.UTF_8);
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

    public EatingOutDraftLocalization localizeEatingOutDraft(UUID userId, String dishName,
            List<EatingOutDraftLocalization.Ingredient> ingredients) {
        long start = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        EatingOutDraftLocalization localized = null;
        String failure = null;
        try {
            localized = provider.localizeEatingOutDraft(eatingOutLocalizerPrompt, codec.write(Map.of(
                    "task", "LOCALIZE_EATING_OUT_DRAFT",
                    "context", Map.of("dishName", dishName, "ingredients", ingredients))));
            localized = validatedLocalization(localized, ingredients);
        } catch (RuntimeException ex) {
            failure = ex instanceof GeminiAiProvider.AiUnavailable ? ex.getMessage() : "GENERATION_FAILED";
            localized = null;
        }
        AiStatus status = localized == null ? AiStatus.UNAVAILABLE : AiStatus.AVAILABLE;
        logs.save(AiGenerationLog.builder().userId(userId).requestId(requestId)
                .feature("LOCALIZE_EATING_OUT_DRAFT").provider("GEMINI").model(provider.model())
                .promptVersion(EATING_OUT_LOCALIZER_PROMPT_VERSION).status(status.name())
                .latencyMs((System.nanoTime() - start) / 1_000_000)
                .tokenCount(localized == null ? null : localized.tokenCount()).failureCode(failure).build());
        return localized == null ? new EatingOutDraftLocalization(dishName, List.copyOf(ingredients), null) : localized;
    }

    private EatingOutDraftLocalization validatedLocalization(EatingOutDraftLocalization localized,
            List<EatingOutDraftLocalization.Ingredient> original) {
        if (localized == null || localized.dishName() == null || localized.dishName().isBlank()
                || localized.dishName().length() > 200 || localized.ingredients() == null
                || localized.ingredients().size() != original.size())
            throw new GeminiAiProvider.AiUnavailable("INVALID_OUTPUT");
        Map<String, String> names = new HashMap<>();
        for (var ingredient : localized.ingredients()) {
            if (ingredient == null || ingredient.key() == null || ingredient.key().isBlank()
                    || ingredient.name() == null || ingredient.name().isBlank() || ingredient.name().length() > 200
                    || names.putIfAbsent(ingredient.key(), ingredient.name().trim()) != null)
                throw new GeminiAiProvider.AiUnavailable("INVALID_OUTPUT");
        }
        if (!names.keySet().equals(original.stream().map(EatingOutDraftLocalization.Ingredient::key)
                .collect(java.util.stream.Collectors.toSet())))
            throw new GeminiAiProvider.AiUnavailable("INVALID_OUTPUT");
        return new EatingOutDraftLocalization(localized.dishName().trim(), original.stream()
                .map(item -> new EatingOutDraftLocalization.Ingredient(item.key(), names.get(item.key())))
                .toList(), localized.tokenCount());
    }
}
