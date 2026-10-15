package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.EatingContext;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.nqt.nutelyt_be.model.response.ChatMealIntent.Type.*;
import static org.junit.jupiter.api.Assertions.*;

class ChatMealIntentResolverTest {
    private final ChatMealIntentResolver resolver = new ChatMealIntentResolver(new FoodNameNormalizer());

    @ParameterizedTest
    @ValueSource(strings = {"Mình muốn nấu bún bò", "tôi muốn ăn bún bò tại nhà",
            "cho tôi công thức làm bún bò", "hôm nay tôi muốn ăn bún bò và nấu tại nhà",
            "Bạn ơi, cho tôi công thức làm bún bò với nhé!", "Hôm nay, mình muốn nấu món bún bò giúp mình nhé"})
    void extractsDishAndCookingContext(String message) {
        var intent = resolver.resolve(message, null);
        assertEquals(DISH, intent.type());
        assertEquals("bún bò", intent.dishName());
        assertEquals(EatingContext.HOME_CUSTOM, intent.eatingContext());
        assertTrue(intent.ingredients().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"tôi có thịt gà, cà chua và trứng", "muốn làm món có nguyên liệu là thịt gà, cà chua và trứng",
            "nấu món gì với thịt gà, cà chua và trứng?", "gợi ý món từ thịt gà, cà chua và trứng nhé",
            "Tôi có thịt gà, cà chua và trứng thì nấu món gì?", "Nguyên liệu: thịt gà; cà chua; trứng"})
    void extractsIngredientNamesForRecommendations(String message) {
        var intent = resolver.resolve(message, EatingContext.HOME_CUSTOM);
        assertEquals(BY_INGREDIENTS, intent.type());
        assertEquals(List.of("thịt gà", "cà chua", "trứng"), intent.ingredients());
        assertEquals(EatingContext.HOME_RECOMMENDATION, intent.eatingContext());
        assertNull(intent.dishName());
    }

    @Test void recognizesIngredientAfterRecommendationCopula() {
        var intent = resolver.resolve("Gợi ý món ăn là thịt gà", null);

        assertEquals(BY_INGREDIENTS, intent.type());
        assertEquals(List.of("thịt gà"), intent.ingredients());
        assertEquals(EatingContext.HOME_RECOMMENDATION, intent.eatingContext());
    }

    @Test void doesNotSplitConjunctionInsideIngredientNames() {
        var intent = resolver.resolve("Tôi có vanilla và cá vàng, cải bắp", null);
        assertEquals(List.of("vanilla", "cá vàng", "cải bắp"), intent.ingredients());
    }

    @Test void doesNotConfuseAccentedFoodNamesWithPronouns() {
        var intent = resolver.resolve("Tôi có tỏi, hành lá và cỏ ngọt", null);
        assertEquals(List.of("tỏi", "hành lá", "cỏ ngọt"), intent.ingredients());
        assertEquals("bánh mì bơ tỏi", resolver.resolve("Mình muốn làm bánh mì bơ tỏi", null).dishName());
        assertEquals("bánh hỏi", resolver.resolve("Mình muốn ăn bánh hỏi", null).dishName());
    }

    @ParameterizedTest
    @ValueSource(strings = {"hôm nay ăn gì", "gợi ý món ăn", "Gợi ý món ăn tại nhà", "gợi ý món ăn là gì",
            "gợi ý giúp tôi vài món ăn", "Mình nên nấu món gì?",
            "gợi ý món ăn tốt cho sức khỏe"})
    void recognizesOpenRecommendations(String message) {
        var intent = resolver.resolve(message, null);
        assertEquals(RECOMMEND, intent.type());
        assertEquals(EatingContext.HOME_RECOMMENDATION, intent.eatingContext());
    }

    @ParameterizedTest
    @ValueSource(strings = {"vì sao", "Vì sao món này nhiều muối?", "có", "không", "đồng ý", "tiếp tục", "cảm ơn",
            "Tôi không muốn ăn bún bò", "Đừng nấu bún bò", "Tôi chưa muốn làm bún bò", "Tôi có thể ăn món này không?",
            "Món này có tốt không?", "Mình muốn nấu ở nhà"})
    void keepsFollowupsAndNegatedRequestsInConversation(String message) {
        var intent = resolver.resolve(message, null);
        assertEquals(GENERAL, intent.type());
        assertNull(intent.dishName());
        assertTrue(intent.ingredients().isEmpty());
    }

    @Test void acceptsBareDishWithoutInventingContext() {
        var intent = resolver.resolve("Bún bò Huế", null);
        assertEquals(DISH, intent.type());
        assertEquals("bún bò huế", intent.dishName());
        assertNull(intent.eatingContext());
    }

    @ParameterizedTest
    @ValueSource(strings = {"gợi ý món bún bò", "gợi ý cho tôi bún bò"})
    void keepsNamedDishInSuggestionRequests(String message) {
        var intent = resolver.resolve(message, EatingContext.EATING_OUT);
        assertEquals(DISH, intent.type());
        assertEquals("bún bò", intent.dishName());
        assertEquals(EatingContext.EATING_OUT, intent.eatingContext());
    }

    @Test void explicitCookingAtHomeCanSwitchRememberedEatingOutContext() {
        var intent = resolver.resolve("muốn nấu bún bò tại nhà", EatingContext.EATING_OUT);
        assertEquals(DISH, intent.type());
        assertEquals("bún bò", intent.dishName());
        assertEquals(EatingContext.HOME_CUSTOM, intent.eatingContext());
    }

    @Test void preservesEatingOutContext() {
        assertEquals(EatingContext.EATING_OUT,
                resolver.resolve("Mình muốn ăn bún bò", EatingContext.EATING_OUT).eatingContext());
        assertEquals(EatingContext.EATING_OUT,
                resolver.resolve("gợi ý món ăn", EatingContext.EATING_OUT).eatingContext());
        assertEquals(EatingContext.EATING_OUT,
                resolver.resolve("tôi có thịt gà", EatingContext.EATING_OUT).eatingContext());
    }

    @Test void infersEatingOutFromMessage() {
        var intent = resolver.resolve("Mình muốn ăn bún bò ở quán", null);
        assertEquals(DISH, intent.type());
        assertEquals("bún bò", intent.dishName());
        assertEquals(EatingContext.EATING_OUT, intent.eatingContext());
    }

    @Test void rejectsOversizedIngredientListsAndNamesWithoutTruncation() {
        String thirty = IntStream.range(0, 30).mapToObj(index -> "nguyên liệu " + index).collect(Collectors.joining(", "));
        assertEquals(30, resolver.resolve("Tôi có " + thirty, null).ingredients().size());
        assertEquals(GENERAL, resolver.resolve("Tôi có " + thirty + ", trứng", null).type());
        assertEquals(BY_INGREDIENTS, resolver.resolve("Tôi có " + "a".repeat(255), null).type());
        assertEquals(GENERAL, resolver.resolve("Tôi có " + "a".repeat(256), null).type());
    }

    @Test void handlesNullEmptyAndMalformedSelectors() {
        assertEquals(GENERAL, resolver.resolve(null, null).type());
        assertEquals(GENERAL, resolver.resolve("  ", null).type());
        assertEquals(GENERAL, resolver.resolve("Tôi có gà,,trứng", null).type());
        assertEquals(GENERAL, resolver.resolve("Tôi muốn nấu " + "a".repeat(256), null).type());
    }
}
