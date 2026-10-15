package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.AiStatus;
import com.nqt.nutelyt_be.entity.AiGenerationLog;
import com.nqt.nutelyt_be.model.response.AiDraft;
import com.nqt.nutelyt_be.model.response.EatingOutDraftLocalization;
import com.nqt.nutelyt_be.repository.AiGenerationLogRepository;
import com.nqt.nutelyt_be.service.interfaces.IAiProvider;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AiOrchestratorTest {
    @Test void validatesEveryProviderDraftAndLogsFallbackInsteadOfExposingMalformedChanges() throws Exception {
        List<AiDraft> invalid = Arrays.asList(null,
                new AiDraft("Có thể cân nhắc.", List.of(), "", Arrays.asList((AiDraft.IngredientChange) null), null),
                new AiDraft("Có thể cân nhắc.", List.of(), "", List.of(new AiDraft.IngredientChange("id", null)), null),
                new AiDraft("Có thể cân nhắc.", Arrays.asList((String) null), "", List.of(), null),
                new AiDraft("Có thể cân nhắc.", List.of("x".repeat(1001)), "", List.of(), null),
                new AiDraft("Có thể cân nhắc.", List.of(), "x".repeat(1001), List.of(), null));
        for (AiDraft draft : invalid) {
            IAiProvider provider = mock(IAiProvider.class);
            AiGenerationLogRepository logs = mock(AiGenerationLogRepository.class);
            when(provider.model()).thenReturn("test-model");
            when(provider.generate(anyString(), anyString())).thenReturn(draft);
            var orchestrator = new AiOrchestrator(provider, logs,
                    new NutritionSnapshotCodec(JsonMapper.builder().build()));

            var result = orchestrator.generate(UUID.randomUUID(), "ADJUST_RECIPE", Map.of());

            assertEquals(AiStatus.UNAVAILABLE, result.result().status());
            assertTrue(result.changes().isEmpty());
            var logged = ArgumentCaptor.forClass(AiGenerationLog.class);
            verify(logs).save(logged.capture());
            assertEquals("UNAVAILABLE", logged.getValue().getStatus());
            assertEquals("INVALID_OUTPUT", logged.getValue().getFailureCode());
        }
    }

    @Test void nonAdjustmentTasksCannotReturnChangesAndNumericClaimsRemainBlocked() throws Exception {
        IAiProvider provider = mock(IAiProvider.class);
        when(provider.model()).thenReturn("test-model");
        var orchestrator = new AiOrchestrator(provider, mock(AiGenerationLogRepository.class),
                new NutritionSnapshotCodec(JsonMapper.builder().build()));
        when(provider.generate(anyString(), anyString())).thenReturn(new AiDraft("Có thể cân nhắc.", List.of(), "",
                List.of(new AiDraft.IngredientChange(UUID.randomUUID().toString(), BigDecimal.ONE)), null));
        assertEquals(AiStatus.UNAVAILABLE, orchestrator.generate(UUID.randomUUID(), "CHAT", Map.of()).result().status());
        when(provider.generate(anyString(), anyString())).thenReturn(new AiDraft("Món này có 100 kcal.",
                List.of(), "", List.of(), null));
        assertEquals(AiStatus.UNAVAILABLE, orchestrator.generate(UUID.randomUUID(), "CHAT", Map.of()).result().status());
    }

    @Test void eatingOutLocalizationPreservesKeysAndFallsBackOnInvalidOutput() throws Exception {
        IAiProvider provider = mock(IAiProvider.class);
        AiGenerationLogRepository logs = mock(AiGenerationLogRepository.class);
        when(provider.model()).thenReturn("test-model");
        var orchestrator = new AiOrchestrator(provider, logs,
                new NutritionSnapshotCodec(JsonMapper.builder().build()));
        var original = List.of(new EatingOutDraftLocalization.Ingredient("1:1", "Rice"));
        when(provider.localizeEatingOutDraft(anyString(), anyString())).thenReturn(
                new EatingOutDraftLocalization("Cơm gà",
                        List.of(new EatingOutDraftLocalization.Ingredient("1:1", "Cơm")), 12));

        var localized = orchestrator.localizeEatingOutDraft(UUID.randomUUID(), "Chicken rice", original);

        assertEquals("Cơm gà", localized.dishName());
        assertEquals("Cơm", localized.ingredients().getFirst().name());

        when(provider.localizeEatingOutDraft(anyString(), anyString())).thenReturn(
                new EatingOutDraftLocalization("Tên sai",
                        List.of(new EatingOutDraftLocalization.Ingredient("unknown", "Bịa")), 8));
        var fallback = orchestrator.localizeEatingOutDraft(UUID.randomUUID(), "Chicken rice", original);

        assertEquals("Chicken rice", fallback.dishName());
        assertEquals(original, fallback.ingredients());
        var captured = ArgumentCaptor.forClass(AiGenerationLog.class);
        verify(logs, times(2)).save(captured.capture());
        assertEquals("AVAILABLE", captured.getAllValues().get(0).getStatus());
        assertEquals("UNAVAILABLE", captured.getAllValues().get(1).getStatus());
        assertEquals("INVALID_OUTPUT", captured.getAllValues().get(1).getFailureCode());
    }
}
