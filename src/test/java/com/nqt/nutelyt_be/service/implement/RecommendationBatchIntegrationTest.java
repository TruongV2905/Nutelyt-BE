package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.model.request.FoodAnalysisRequest;
import com.nqt.nutelyt_be.model.request.MealLogRequest;
import com.nqt.nutelyt_be.model.request.MealRecommendationRequest;
import com.nqt.nutelyt_be.service.interfaces.IFoodAnalysis;
import com.nqt.nutelyt_be.service.interfaces.IMealLog;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationBatchIntegrationTest {
    private AnnotationConfigApplicationContext context;
    private TransactionTemplate transaction;
    private EntityManager entityManager;
    private UUID userId;
    private UUID gramId;
    private final List<UUID> nutrientIds = new ArrayList<>();
    private final List<UUID> allergyIds = new ArrayList<>();

    @BeforeEach
    void setup() {
        context = new AnnotationConfigApplicationContext(AiMealFlowIntegrationTest.Config.class);
        transaction = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
        entityManager = context.getBean("entityManager", EntityManager.class);
        transaction.executeWithoutResult(status -> {
            User user = User.builder().email("recommendation-batch@example.test").password("unused")
                    .fullName("Batch test").role(Role.CLIENT).gender(Gender.MALE).build();
            entityManager.persist(user);
            userId = user.getId();
            HealthGoal goal = HealthGoal.builder().code("MAINTAIN").name("Maintain").build();
            entityManager.persist(goal);
            entityManager.persist(HealthProfile.builder().user(user).healthGoal(goal).build());
            Unit gram = Unit.builder().code("GRAM").name("Gram").symbol("g").build();
            entityManager.persist(gram);
            gramId = gram.getId();
            for (String code : List.of("ENERGY", "PROTEIN", "CARBOHYDRATE", "FAT", "SUGAR", "SODIUM", "FIBER")) {
                Nutrient nutrient = Nutrient.builder().code(code).name(code)
                        .unit(code.equals("ENERGY") ? "kcal" : code.equals("SODIUM") ? "mg" : "g").build();
                entityManager.persist(nutrient);
                nutrientIds.add(nutrient.getId());
            }
            for (String code : List.of("TEST_ALLERGY_A", "TEST_ALLERGY_B")) {
                Allergy allergy = Allergy.builder().code(code).name(code).build();
                entityManager.persist(allergy);
                allergyIds.add(allergy.getId());
            }
        });
    }

    @AfterEach
    void close() {
        context.close();
    }

    @Test
    void candidateGrowthDoesNotMultiplyQueriesOrNutritionWhenFoodsHaveMultipleSafetyEntries() {
        UUID recentRecipe = seedRecipe(0);
        var statistics = context.getBean(EntityManagerFactory.class).unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        var request = new MealRecommendationRequest(null, EatingContext.HOME_RECOMMENDATION,
                RecommendationInputMode.AI_AUTO, List.of(), null, 10);
        var candidates = context.getBean(RecommendationCandidateService.class);
        var first = candidates.select(userId, request);
        long baselineQueries = statistics.getPrepareStatementCount();
        assertEquals(1, first.candidates().size());
        assertEquals(new BigDecimal("150.0000"), first.candidates().getFirst().nutrition().get("ENERGY").amount());

        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId,
                new FoodAnalysisRequest(null, EatingContext.HOME_CUSTOM, recentRecipe, null, BigDecimal.ONE));
        context.getBean(IMealLog.class).eat(userId, new MealLogRequest(analysis.id(), UUID.randomUUID(),
                BigDecimal.ONE, MealType.LUNCH, Instant.now().minusSeconds(60)));
        for (int index = 1; index < 12; index++) seedRecipe(index);

        statistics.clear();
        var expanded = candidates.select(userId, request);
        long expandedQueries = statistics.getPrepareStatementCount();
        assertEquals(10, expanded.candidates().size());
        assertTrue(expanded.candidates().stream().noneMatch(candidate -> candidate.recipeId().equals(recentRecipe)));
        assertTrue(expanded.candidates().stream()
                .allMatch(candidate -> new BigDecimal("150.0000").equals(candidate.nutrition().get("ENERGY").amount())));
        assertTrue(baselineQueries > 0);
        assertEquals(baselineQueries, expandedQueries,
                "Candidate ingredients, nutrient facts, safety data and recent recipe IDs must use bounded queries");
    }

    private UUID seedRecipe(int index) {
        return transaction.execute(status -> {
            Unit gram = entityManager.getReference(Unit.class, gramId);
            Food food = Food.builder().name("Ingredient " + index).normalizedName("ingredient " + index)
                    .type(FoodType.INGREDIENT).safetyReviewed(true).build();
            for (UUID allergyId : allergyIds) food.getAllergies().add(entityManager.getReference(Allergy.class, allergyId));
            food.getIncompatibleDietCodes().addAll(List.of("TEST_DIET_A", "TEST_DIET_B"));
            entityManager.persist(food);
            for (UUID nutrientId : nutrientIds) {
                entityManager.persist(FoodNutrient.builder().food(food)
                        .nutrient(entityManager.getReference(Nutrient.class, nutrientId)).amount(new BigDecimal("100"))
                        .basisQuantity(new BigDecimal("100")).basisUnit(gram).build());
            }
            Food dish = Food.builder().name("Dish " + index).normalizedName("dish " + index).type(FoodType.DISH).build();
            entityManager.persist(dish);
            Recipe recipe = Recipe.builder().food(dish).name("Recipe " + index).servings(1)
                    .sourceType(RecipeSourceType.DATASET).build();
            recipe.getIngredients().add(RecipeIngredient.builder().recipe(recipe).food(food).unit(gram)
                    .quantity(new BigDecimal("100")).rawText("100g main ingredient").displayOrder(0).build());
            recipe.getIngredients().add(RecipeIngredient.builder().recipe(recipe).food(food).unit(gram)
                    .quantity(new BigDecimal("50")).rawText("50g extra ingredient").displayOrder(1).build());
            entityManager.persist(recipe);
            return recipe.getId();
        });
    }
}
