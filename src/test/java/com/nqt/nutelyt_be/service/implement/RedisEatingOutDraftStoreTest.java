package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.service.interfaces.IEatingOutDraftStore;
import com.nqt.nutelyt_be.service.interfaces.ILogMeal;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedisEatingOutDraftStoreTest {

    @Test
    void draftPayloadRoundTripsThroughTheSharedRedisCodec() {
        var codec = new NutritionSnapshotCodec(JsonMapper.builder().build());
        Instant expiresAt = Instant.now().plusSeconds(900).truncatedTo(ChronoUnit.MILLIS);
        var draft = new IEatingOutDraftStore.Draft(91, "Chicken rice",
                List.of(new ILogMeal.FoodItem("1", List.of(
                        new ILogMeal.Candidate(41, "Chicken rice", new BigDecimal("0.94"))))),
                List.of(new ILogMeal.Ingredient("1:1", "1", 71L, null,
                        "Rice", new BigDecimal("250"), "g")),
                IEatingOutDraftStore.Stage.INGREDIENTS_READY, expiresAt);

        IEatingOutDraftStore.Draft restored = codec.read(codec.write(draft), IEatingOutDraftStore.Draft.class);

        assertEquals(draft, restored);
    }
}
