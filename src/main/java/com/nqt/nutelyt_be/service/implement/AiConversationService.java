package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.EatingContext;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.RecommendationInputMode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;

@Service @RequiredArgsConstructor
public class AiConversationService implements IAiConversation {
    private final ChatPersistenceService persistence;
    private final MealDataService data;
    private final IFoodAnalysis analyses;
    private final IMealLog meals;
    private final AiOrchestrator ai;
    private final ChatMealIntentResolver intents;
    private final RecommendationCandidateService recommendations;
    public AiConversationResponse create(UUID userId, AiConversationRequest request) { return persistence.create(userId, request); }
    public PageResponse<AiMessageResponse> history(UUID userId, UUID id, HistoryRequest request) { return persistence.history(userId, id, request); }
    public PageResponse<AiConversationResponse> conversations(UUID userId, HistoryRequest request) { return persistence.conversations(userId, request); }
    public AiMessageResponse send(UUID userId, UUID id, AiMessageRequest request) {
        if (request.analysisId() == null && (request.recipeId() != null || isConfirmation(request.content()))) {
            var confirmation = persistence.confirmPending(userId, id, request.content(), request.eatingContext(), request.recipeId());
            if (confirmation.isPresent()) return confirmation.get();
        }
        var recent = persistence.recent(userId, id);
        var context = new LinkedHashMap<String, Object>();
        var profile = data.context(userId);
        context.put("profile", Map.of("diet", Objects.toString(profile.dietCode(), ""),
                "goal", Objects.toString(profile.goalCode(), ""), "conditions", profile.medicalConditionCodes(),
                "allergies", profile.allergies(),
                "customAllergies", profile.customAllergies()));
        context.put("recentMessages", recent);
        context.put("message", request.content());
        context.put("recentNutrition", meals.dashboard(userId));
        var eatingContext = request.eatingContext();
        if (request.analysisId() != null) {
            var analysis = analyses.get(userId, request.analysisId());
            if (analysis.conversationId() != null && !id.equals(analysis.conversationId()))
                throw new GlobalException(ErrorCode.CONFLICT, "analysis belongs to another conversation");
            if (eatingContext == null) eatingContext = analysis.eatingContext();
            context.put("dish", analysis.recipe().getName());
            context.put("nutrition", analysis.nutrition());
            context.put("assessment", analysis.assessment());
        }
        var memory = persistence.remember(userId, id, eatingContext, request.analysisId());
        context.put("eatingContext", memory.eatingContext());
        if (request.analysisId() == null && memory.analysisId() != null) {
            var previous = analyses.get(userId, memory.analysisId());
            context.put("dish", previous.recipe().getName());
            context.put("nutrition", previous.nutrition());
            context.put("assessment", previous.assessment());
        }
        var intent = request.analysisId() == null && !isConfirmation(request.content())
                ? intents.resolve(request.content(), memory.eatingContext())
                : new ChatMealIntent(ChatMealIntent.Type.GENERAL, null, List.of(), null);
        EatingContext effectiveContext = request.eatingContext() != null ? request.eatingContext()
                : intent.eatingContext() != null ? intent.eatingContext() : memory.eatingContext();
        boolean mealRequest = intent.type() != ChatMealIntent.Type.GENERAL;
        List<AiRecipeCard> cards = List.of();
        if (mealRequest) {
            context.remove("dish");
            context.remove("nutrition");
            context.remove("assessment");
            if (effectiveContext == null) effectiveContext = intent.type() == ChatMealIntent.Type.DISH
                    ? EatingContext.HOME_CUSTOM : EatingContext.HOME_RECOMMENDATION;
            cards = prepareCards(userId, id, intent, effectiveContext, context);
            context.put("eatingContext", effectiveContext);
            context.put("mealIntent", intent.type());
            context.put("catalogMatchCount", cards.size());
            context.put("chatRecipes", cards.stream().map(this::cardFacts).toList());
            if (cards.size() == 1) context.put("chatRecipe", cardFacts(cards.getFirst()));
            context.put("recipeConfirmed", false);
        } else if (!memory.pendingCards().isEmpty()) {
            context.put("chatRecipes", memory.pendingCards().stream().map(this::cardFacts).toList());
            if (memory.pendingCard() != null) context.put("chatRecipe", cardFacts(memory.pendingCard()));
            context.put("recipeConfirmed", false);
        }

        persistence.appendUser(userId, id, request.content());
        AiResult result = ai.generate(userId, "CHAT", context).result();
        result = result.withCards(cards);
        return persistence.appendAssistant(userId, id, result, memory.turnId(), effectiveContext, mealRequest);
    }

    private List<AiRecipeCard> prepareCards(UUID userId, UUID conversationId, ChatMealIntent intent,
            EatingContext context, Map<String, Object> aiContext) {
        if (intent.type() == ChatMealIntent.Type.DISH) {
            aiContext.put("requestedDish", intent.dishName());
            return data.prepareChatRecipes(userId, intent.dishName(), context, 3).stream()
                    .map(prepared -> toCard(prepared, true)).toList();
        }
        boolean byIngredients = intent.type() == ChatMealIntent.Type.BY_INGREDIENTS;
        var ingredients = byIngredients ? intent.ingredients().stream()
                .map(name -> new MealRecommendationRequest.IngredientInput(null, name)).toList() : List.<MealRecommendationRequest.IngredientInput>of();
        var selected = recommendations.select(userId, new MealRecommendationRequest(conversationId,
                EatingContext.HOME_RECOMMENDATION, byIngredients ? RecommendationInputMode.BY_INGREDIENTS
                : RecommendationInputMode.AI_AUTO, ingredients, null, 3));
        aiContext.put("requestedIngredients", intent.ingredients());
        aiContext.put("unresolvedIngredients", selected.unresolved());
        aiContext.put("candidatePoolTruncated", selected.truncated());
        return selected.candidates().stream().map(candidate -> {
            var prepared = data.prepare(userId, new FoodAnalysisRequest(null, context, candidate.recipeId(), null,
                    java.math.BigDecimal.ONE));
            var card = toCard(prepared, true);
            return new AiRecipeCard(card.recipeId(), card.name(), card.imageUrl(), card.recipe(), card.nutrition(),
                    card.assessment(), card.recommendedServing(), card.actions(), true, candidate.ingredientCoverage(),
                    candidate.matchedIngredients(), candidate.missingIngredients(), candidate.optionalIngredients());
        }).toList();
    }

    private Map<String, Object> cardFacts(AiRecipeCard card) {
        var facts = new LinkedHashMap<String, Object>();
        facts.put("dishName", card.name());
        facts.put("nutrition", card.nutrition());
        facts.put("assessment", card.assessment());
        facts.put("portion", card.recommendedServing());
        facts.put("actions", card.actions());
        facts.put("ingredientCoverage", card.ingredientCoverage());
        facts.put("matchedIngredients", card.matchedIngredients());
        facts.put("missingIngredients", card.missingIngredients());
        return facts;
    }

    private AiRecipeCard toCard(MealDataService.Prepared prepared, boolean requiresConfirmation) {
        var food = prepared.detail().getFood();
        return new AiRecipeCard(prepared.recipe().getId(), prepared.detail().getName(),
                food == null ? null : food.getImageUrl(), prepared.detail(), prepared.nutrients(),
                prepared.assessment(), prepared.portion(), prepared.actions(), requiresConfirmation);
    }

    private boolean isConfirmation(String content) {
        if (content == null) return false;
        String normalized = content.toLowerCase(Locale.ROOT).strip()
                .replaceAll("[.!?,]+", "").replaceAll("\\s+", " ");
        return Set.of("có", "co", "có nhé", "đồng ý", "tiếp tục", "được", "ok", "okay", "yes", "muốn ăn")
                .contains(normalized);
    }
}
