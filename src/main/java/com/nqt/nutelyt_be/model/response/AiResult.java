package com.nqt.nutelyt_be.model.response;
import com.nqt.nutelyt_be.constant.AiStatus;
import java.time.Instant;
import java.util.List;
public record AiResult(AiStatus status, String summary, List<String> suggestions,
        String followUp, String provider, String model, String promptVersion, Instant generatedAt,
        List<AiRecipeCard> cards) {
    public AiResult {
        suggestions = suggestions == null ? List.of() : List.copyOf(suggestions);
        cards = cards == null ? List.of() : List.copyOf(cards);
    }

    public AiResult(AiStatus status, String summary, List<String> suggestions,
            String followUp, String provider, String model, String promptVersion, Instant generatedAt) {
        this(status, summary, suggestions, followUp, provider, model, promptVersion, generatedAt, List.of());
    }

    public AiResult withCards(List<AiRecipeCard> cards) {
        return new AiResult(status, summary, suggestions, followUp, provider, model, promptVersion,
                generatedAt, cards == null ? List.of() : List.copyOf(cards));
    }
}
