package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.AiNutritionProperties;
import com.nqt.nutelyt_be.config.LogMealProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.*;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.service.interfaces.*;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AiMealFlowIntegrationTest {
    private AnnotationConfigApplicationContext context;
    private UUID userId, otherUserId, recipeId, ingredientId, ingredientFoodId, gramId;
    private TransactionTemplate tx;
    private EntityManager em;

    @TestConfiguration @EnableTransactionManagement
    @EnableJpaRepositories(basePackages = "com.nqt.nutelyt_be.repository")
    @ComponentScan(basePackages = "com.nqt.nutelyt_be.mapper")
    @Import({NutritionSnapshotCodec.class, NutritionService.class, FoodNameNormalizer.class,
            MealDataService.class, CatalogSafetyRule.class, NutrientLimitRule.class, HealthRuleEngine.class,
            HomeCustomStrategy.class, HomeRecommendationStrategy.class, EatingOutStrategy.class,
            MealInteractionStrategyFactory.class, AnalysisPersistenceService.class, FoodAnalysisService.class,
            MealLogService.class, AiOrchestrator.class, ChatPersistenceService.class, AiConversationService.class, ChatMealIntentResolver.class,
            RecommendationCandidateService.class, MealRecommendationService.class,
            AdjustmentPersistenceService.class, RecipeAdjustmentService.class})
    static class Config {
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory() {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
            factory.setPackagesToScan("com.nqt.nutelyt_be.entity");
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "create-drop"));
            return factory;
        }
        @Bean JpaTransactionManager transactionManager(EntityManagerFactory factory) { return new JpaTransactionManager(factory); }
        @Bean EntityManager entityManager(EntityManagerFactory factory) { return SharedEntityManagerCreator.createSharedEntityManager(factory); }
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean AiNutritionProperties aiNutritionProperties() {
            return new AiNutritionProperties();
        }
        @Bean LogMealProperties logMealProperties() { return new LogMealProperties(); }
        @Bean IAiProvider provider() {
            IAiProvider provider = mock(IAiProvider.class);
            when(provider.model()).thenReturn("test-gemini");
            when(provider.generate(anyString(), anyString())).thenReturn(new AiDraft("Bạn có thể cân nhắc món này.",
                    List.of("Tham khảo dữ liệu dinh dưỡng trước khi chọn."), "Bạn muốn xem thêm điều gì?", List.of(), 30));
            return provider;
        }
        @Bean ILogMeal logMeal() { return mock(ILogMeal.class); }
        @Bean IEatingOutDraftStore eatingOutDraftStore() { return new InMemoryEatingOutDraftStore(); }
    }

    static class InMemoryEatingOutDraftStore implements IEatingOutDraftStore {
        private final Map<String, Draft> values = new ConcurrentHashMap<>();
        @Override public void save(UUID userId, UUID draftId, Draft draft) { values.put(key(userId, draftId), draft); }
        @Override public Draft get(UUID userId, UUID draftId) {
            Draft value = values.get(key(userId, draftId));
            if (value == null) throw new GlobalException(ErrorCode.NOT_FOUND);
            return value;
        }
        @Override public void delete(UUID userId, UUID draftId) { values.remove(key(userId, draftId)); }
        private String key(UUID userId, UUID draftId) { return userId + ":" + draftId; }
    }

    @BeforeEach void setup() {
        context = new AnnotationConfigApplicationContext(Config.class);
        tx = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
        em = context.getBean("entityManager", EntityManager.class);
        tx.executeWithoutResult(status -> {
            var rule = new NutrientRule();
            rule.setCode("TEST_ENERGY"); rule.setNutrientCode("ENERGY"); rule.setUnit("kcal");
            rule.setReferencePerMeal(new BigDecimal("1000")); rule.setGoalCodes(Set.of("MAINTAIN"));
            rule.setReference("Synthetic test threshold, not a clinical reference");
            em.persist(rule);
            User user = user("client"); em.persist(user); userId = user.getId();
            User other = user("other"); em.persist(other); otherUserId = other.getId();
            HealthGoal goal = HealthGoal.builder().code("MAINTAIN").name("Maintain").build(); em.persist(goal);
            em.persist(HealthProfile.builder().user(user).healthGoal(goal).build());
            Unit gram = Unit.builder().code("GRAM").name("Gram").symbol("g").build(); em.persist(gram); gramId = gram.getId();
            Food ingredient = Food.builder().name("Đậu").normalizedName("đậu").type(FoodType.INGREDIENT).safetyReviewed(true).build();
            em.persist(ingredient); ingredientFoodId = ingredient.getId();
            em.persist(FoodAlias.builder().food(ingredient).alias("beans").normalizedAlias("beans").build());
            for (String code : List.of("ENERGY", "PROTEIN", "CARBOHYDRATE", "FAT", "SUGAR", "SODIUM", "FIBER")) {
                Nutrient nutrient = Nutrient.builder().code(code).name(code).unit(code.equals("ENERGY") ? "kcal" : code.equals("SODIUM") ? "mg" : "g").build();
                em.persist(nutrient);
                em.persist(FoodNutrient.builder().food(ingredient).nutrient(nutrient)
                        .amount(new BigDecimal(code.equals("ENERGY") ? "200" : "20"))
                        .basisQuantity(new BigDecimal("100")).basisUnit(gram).build());
            }
            Food dish = Food.builder().name("Đậu hấp").normalizedName("đậu hấp").type(FoodType.DISH).build(); em.persist(dish);
            Recipe recipe = Recipe.builder().food(dish).name("Đậu hấp").servings(2).sourceType(RecipeSourceType.DATASET).build();
            recipe.getIngredients().add(RecipeIngredient.builder().recipe(recipe).food(ingredient).quantity(new BigDecimal("100"))
                    .unit(gram).rawText("100 g đậu").displayOrder(1).build());
            recipe.getSteps().add(RecipeStep.builder().recipe(recipe).stepNumber(1).instruction("Hấp nguyên liệu.").build());
            em.persist(recipe); em.flush();
            recipeId = recipe.getId(); ingredientId = recipe.getIngredients().getFirst().getId();
        });
    }
    @AfterEach void close() { context.close(); }
    private User user(String name) {
        return User.builder().email(name + "@example.test").password("unused").fullName(name)
                .role(Role.CLIENT).gender(Gender.MALE).build();
    }
    private FoodAnalysisRequest request(EatingContext eatingContext) {
        return new FoodAnalysisRequest(null, eatingContext, recipeId, null, BigDecimal.ONE);
    }

    @Test void contextsUseFactsAndFallbackWhileHistoriesRemainSeparate() {
        var service = context.getBean(IFoodAnalysis.class);
        var logs = context.getBean(MealLogRepository.class);
        var home = service.analyze(userId, request(EatingContext.HOME_CUSTOM));
        assertEquals(new BigDecimal("100.0000"), home.nutrition().get("ENERGY").amount());
        assertEquals(100, home.assessment().score());
        assertEquals(AiStatus.AVAILABLE, home.ai().status());
        assertTrue(home.actions().contains("ADJUST_RECIPE"));
        var outside = service.analyze(userId, request(EatingContext.EATING_OUT));
        assertEquals(DataConfidence.ESTIMATED, outside.nutrition().get("ENERGY").confidence());
        assertFalse(outside.actions().contains("ADJUST_RECIPE"));
        assertNotNull(service.eatingOutGuidance(userId, outside.id()));
        assertThrows(GlobalException.class, () -> service.eatingOutGuidance(userId, home.id()));
        assertThrows(GlobalException.class, () -> service.get(otherUserId, home.id()));
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString())).thenThrow(new RuntimeException("provider down"));
        var fallback = service.analyze(userId, request(EatingContext.HOME_RECOMMENDATION));
        assertEquals(AiStatus.UNAVAILABLE, fallback.ai().status());
        assertEquals(new BigDecimal("100.0000"), fallback.nutrition().get("ENERGY").amount());
        assertEquals(3, context.getBean(FoodAnalysisRepository.class).count());
        assertEquals(0, logs.count());
        assertEquals(4, context.getBean(AiGenerationLogRepository.class).count());
    }

    @Test void eatingOutImageUsesLogMealFactsAndPersistsAnOwnedSnapshot() {
        Map<String, NutrientValue> nutrients = new LinkedHashMap<>();
        nutrients.put("ENERGY", new NutrientValue("kcal", new BigDecimal("200"), DataConfidence.ESTIMATED));
        nutrients.put("PROTEIN", new NutrientValue("g", new BigDecimal("20"), DataConfidence.ESTIMATED));
        nutrients.put("CARBOHYDRATE", new NutrientValue("g", new BigDecimal("15"), DataConfidence.ESTIMATED));
        nutrients.put("FAT", new NutrientValue("g", new BigDecimal("8"), DataConfidence.ESTIMATED));
        nutrients.put("SUGAR", new NutrientValue("g", new BigDecimal("2"), DataConfidence.ESTIMATED));
        nutrients.put("SODIUM", new NutrientValue("mg", new BigDecimal("300"), DataConfidence.ESTIMATED));
        nutrients.put("FIBER", new NutrientValue("g", new BigDecimal("4"), DataConfidence.ESTIMATED));
        when(context.getBean(ILogMeal.class).analyze(any())).thenReturn(new ILogMeal.Result(987, "Steamed beans",
                List.of(new ILogMeal.Ingredient("beans", new BigDecimal("100"), "g")), nutrients));
        var request = new EatingOutImageAnalysisRequest();
        request.setImage(new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1}));
        request.setServingAmount(BigDecimal.ONE);

        FoodAnalysisResponse response = context.getBean(IFoodAnalysis.class).analyzeEatingOutImage(userId, request);

        assertNotNull(response.id());
        assertEquals(EatingContext.EATING_OUT, response.eatingContext());
        assertEquals("LOGMEAL", response.source().provider());
        assertEquals("987", response.source().externalId());
        assertEquals(100, response.assessment().score());
        assertEquals(DataConfidence.ESTIMATED, response.nutrition().get("ENERGY").confidence());
        assertTrue(response.actions().contains("EATING_OUT_GUIDANCE"));
        tx.executeWithoutResult(status -> assertNull(em.find(FoodAnalysis.class, response.id()).getFood()));
        assertEquals(response.id(), context.getBean(IFoodAnalysis.class).get(userId, response.id()).id());
        assertThrows(GlobalException.class, () -> context.getBean(IFoodAnalysis.class).get(otherUserId, response.id()));
    }

    @Test void eatingOutConfirmationFlowUsesUserEditedAmountsAndRecordsEatenMeal() {
        ILogMeal provider = context.getBean(ILogMeal.class);
        var candidates = List.of(new ILogMeal.Candidate(41, "Steamed beans", new BigDecimal("0.91")));
        when(provider.recognize(any())).thenReturn(new ILogMeal.Recognition(991, "Steamed beans",
                List.of(new ILogMeal.FoodItem("1", candidates))));
        var detectedIngredient = new ILogMeal.Ingredient("1:1", "1", 71L, null,
                "beans", new BigDecimal("100"), "g");
        when(provider.confirmRecognizedDishes(any())).thenReturn(
                new ILogMeal.IngredientResult(991, "Steamed beans", List.of(detectedIngredient)));
        when(context.getBean(IAiProvider.class).localizeEatingOutDraft(anyString(), anyString())).thenReturn(
                new EatingOutDraftLocalization("Đậu hấp",
                        List.of(new EatingOutDraftLocalization.Ingredient("1:1", "đậu")), 10));
        Map<String, NutrientValue> nutrients = new LinkedHashMap<>();
        nutrients.put("ENERGY", new NutrientValue("kcal", new BigDecimal("300"), DataConfidence.ESTIMATED));
        nutrients.put("PROTEIN", new NutrientValue("g", new BigDecimal("30"), DataConfidence.ESTIMATED));
        nutrients.put("CARBOHYDRATE", new NutrientValue("g", new BigDecimal("22.5"), DataConfidence.ESTIMATED));
        nutrients.put("FAT", new NutrientValue("g", new BigDecimal("12"), DataConfidence.ESTIMATED));
        nutrients.put("SUGAR", new NutrientValue("g", new BigDecimal("3"), DataConfidence.ESTIMATED));
        nutrients.put("SODIUM", new NutrientValue("mg", new BigDecimal("450"), DataConfidence.ESTIMATED));
        nutrients.put("FIBER", new NutrientValue("g", new BigDecimal("6"), DataConfidence.ESTIMATED));
        when(provider.analyzeConfirmedIngredients(any(), any())).thenAnswer(invocation ->
                new ILogMeal.Result(991, invocation.<ILogMeal.IngredientResult>getArgument(0).dishName(),
                        invocation.getArgument(1), nutrients));
        IFoodAnalysis service = context.getBean(IFoodAnalysis.class);
        var recognitionRequest = new EatingOutRecognitionRequest();
        recognitionRequest.setImage(new MockMultipartFile("image", "meal.jpg", "image/jpeg", new byte[]{1}));

        EatingOutRecognitionResponse recognition = service.recognizeEatingOutImage(userId, recognitionRequest);
        var editedRequest = new EatingOutDraftAnalysisRequest(null,
                List.of(new EatingOutDraftAnalysisRequest.IngredientAmount("1:1", new BigDecimal("150"))));
        GlobalException wrongStage = assertThrows(GlobalException.class,
                () -> service.analyzeEatingOutDraft(userId, recognition.draftId(), editedRequest));
        assertEquals(ErrorCode.CONFLICT, wrongStage.getErrorCode());
        EatingOutIngredientDraftResponse ingredients = service.confirmEatingOutDish(userId, recognition.draftId());
        assertThrows(GlobalException.class, () -> service.confirmEatingOutDish(otherUserId, recognition.draftId()));
        GlobalException wrongKey = assertThrows(GlobalException.class, () -> service.analyzeEatingOutDraft(userId,
                recognition.draftId(), new EatingOutDraftAnalysisRequest(null,
                        List.of(new EatingOutDraftAnalysisRequest.IngredientAmount("missing", BigDecimal.ONE)))));
        assertEquals(ErrorCode.DATA_INVALID, wrongKey.getErrorCode());
        GlobalException zeroAmount = assertThrows(GlobalException.class, () -> service.analyzeEatingOutDraft(userId,
                recognition.draftId(), new EatingOutDraftAnalysisRequest(null,
                        List.of(new EatingOutDraftAnalysisRequest.IngredientAmount("1:1", BigDecimal.ZERO)))));
        assertEquals(ErrorCode.DATA_INVALID, zeroAmount.getErrorCode());
        UUID clientRequestId = UUID.randomUUID();
        Instant consumedAt = Instant.now().minusSeconds(1);
        EatingOutMealConfirmationResponse confirmed = service.confirmEatingOutMeal(userId, recognition.draftId(),
                new EatingOutMealConfirmationRequest(null, "Green bean bowl",
                        List.of(
                                new EatingOutDraftAnalysisRequest.IngredientAmount(
                                        "1:1", "green beans", new BigDecimal("150")),
                                new EatingOutDraftAnalysisRequest.IngredientAmount(
                                        "added:onion", "onion", new BigDecimal("25"))),
                        clientRequestId, MealType.LUNCH, consumedAt));
        FoodAnalysisResponse analysis = confirmed.analysis();

        assertEquals("Steamed beans", recognition.dishName());
        assertEquals("Đậu hấp", ingredients.dishName());
        assertEquals("đậu", ingredients.ingredients().getFirst().name());
        assertEquals(new BigDecimal("100"), ingredients.ingredients().getFirst().amount());
        assertEquals(new BigDecimal("150"), analysis.recipe().getIngredients().getFirst().getQuantity());
        assertEquals(2, analysis.recipe().getIngredients().size());
        assertEquals("onion", analysis.recipe().getIngredients().get(1).getFood().getName());
        assertEquals(new BigDecimal("25"), analysis.recipe().getIngredients().get(1).getQuantity());
        assertEquals("Green bean bowl", analysis.recipe().getName());
        assertEquals("green beans", analysis.recipe().getIngredients().getFirst().getFood().getName());
        assertEquals(new BigDecimal("300.0000"), analysis.nutrition().get("ENERGY").amount());
        assertEquals(analysis.id(), confirmed.mealLog().analysisId());
        assertEquals(clientRequestId, confirmed.mealLog().clientRequestId());
        assertEquals(MealType.LUNCH, confirmed.mealLog().mealType());
        assertEquals(new BigDecimal("300.0000"), confirmed.mealLog().nutrition().get("ENERGY").amount());
        tx.executeWithoutResult(status -> assertEquals(MealDecision.EAT,
                em.find(FoodAnalysis.class, analysis.id()).getDecision()));
        assertThrows(GlobalException.class, () -> service.confirmEatingOutDish(userId, recognition.draftId()));
        verify(provider).analyzeConfirmedIngredients(any(), argThat(values ->
                values.size() == 2 && values.getFirst().amount().compareTo(new BigDecimal("150")) == 0
                        && "green beans".equals(values.getFirst().name()) && values.getFirst().providerId() == null
                        && "onion".equals(values.get(1).name()) && values.get(1).providerId() == null
                        && "g".equals(values.get(1).unit())));
    }

    @Test void dishFactsPerServingBackfillIncompleteRecipeNutritionAndKeepRecipeSteps() {
        tx.executeWithoutResult(status -> {
            em.createQuery("delete from FoodNutrient fact where fact.food.id = :foodId")
                    .setParameter("foodId", ingredientFoodId).executeUpdate();
            Unit serving = Unit.builder().code("SERVING").name("Serving").symbol("serving").build();
            em.persist(serving);
            Food dish = em.find(Recipe.class, recipeId).getFood();
            dish.setSafetyReviewed(true);
            for (Nutrient nutrient : em.createQuery("select nutrient from Nutrient nutrient", Nutrient.class).getResultList()) {
                em.persist(FoodNutrient.builder().food(dish).nutrient(nutrient)
                        .amount(new BigDecimal(nutrient.getCode().equals("ENERGY") ? "300" : "30"))
                        .basisQuantity(BigDecimal.ONE).basisUnit(serving).build());
            }
            em.flush();
        });

        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.HOME_CUSTOM));

        assertEquals(new BigDecimal("300.0000"), analysis.nutrition().get("ENERGY").amount());
        assertEquals(DataConfidence.KNOWN, analysis.recipe().getNutrition().getConfidence());
        assertEquals(1, analysis.recipe().getSteps().size());
        assertEquals(100, analysis.assessment().score());
    }

    @Test void eatIsIdempotentAndDashboardUsesImmutableSnapshotsOnly() {
        var analyses = context.getBean(IFoodAnalysis.class);
        var meals = context.getBean(IMealLog.class);
        var analysis = analyses.analyze(userId, request(EatingContext.HOME_CUSTOM));
        meals.decide(userId, analysis.id(), new AnalysisDecisionRequest(MealDecision.NOT_EAT));
        assertEquals(0, context.getBean(MealLogRepository.class).count());
        assertEquals(0, meals.dashboard(userId).mealCount());
        var request = new MealLogRequest(analysis.id(), UUID.randomUUID(), new BigDecimal("0.5"),
                MealType.DINNER, Instant.now().minusSeconds(60).truncatedTo(ChronoUnit.MICROS));
        var first = meals.eat(userId, request);
        var retry = meals.eat(userId, request);
        assertEquals(first.id(), retry.id());
        assertEquals(new BigDecimal("50.0000"), first.nutrition().get("ENERGY").amount());
        assertThrows(GlobalException.class, () -> meals.eat(userId, new MealLogRequest(analysis.id(),
                request.clientRequestId(), BigDecimal.ONE, request.mealType(), request.consumedAt())));
        assertThrows(GlobalException.class, () -> meals.eat(otherUserId, new MealLogRequest(analysis.id(),
                UUID.randomUUID(), BigDecimal.ONE, request.mealType(), request.consumedAt())));
        assertThrows(GlobalException.class, () -> meals.decide(userId, analysis.id(), new AnalysisDecisionRequest(MealDecision.NOT_EAT)));
        tx.executeWithoutResult(status -> em.createQuery("update FoodNutrient n set n.amount = 999").executeUpdate());
        DashboardResponse dashboard = meals.dashboard(userId, 14);
        assertEquals(new BigDecimal("50.0000"), dashboard.totals().get("ENERGY").amount());
        assertEquals(new BigDecimal("3.5714"), dashboard.averages().get("ENERGY").amount());
        assertEquals(14, dashboard.days().size());
        assertEquals(14, dashboard.trackedDays());
        assertEquals(1, dashboard.daysWithMeals());
        assertEquals(1, dashboard.mealCount());
        assertEquals(first.id(), dashboard.recentMeals().getFirst().mealLogId());
        assertFalse(dashboard.foodGroups().isEmpty());
        DashboardResponse currentWeek = meals.dashboard(userId);
        assertEquals(DayOfWeek.MONDAY, currentWeek.from().getDayOfWeek());
        assertEquals(DayOfWeek.SUNDAY, currentWeek.to().getDayOfWeek());
        assertEquals(currentWeek.from().plusDays(6), currentWeek.to());
        assertEquals(currentWeek.from(), currentWeek.days().getFirst().date());
        assertEquals(currentWeek.to(), currentWeek.days().getLast().date());
        assertEquals(AiStatus.AVAILABLE, meals.weeklyInsight(userId, 7).status());
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString()))
                .thenThrow(new RuntimeException("provider unavailable"));
        assertEquals(AiStatus.UNAVAILABLE, meals.weeklyInsight(otherUserId, 7).status());
        assertEquals(new BigDecimal("100.0000"), analyses.get(userId, analysis.id()).nutrition().get("ENERGY").amount());
        assertEquals(0, meals.dashboard(otherUserId).mealCount());
    }

    @Test void recommendationsResolveAliasesAndFilterRecordedAllergyConflicts() {
        var service = context.getBean(IMealRecommendation.class);
        var request = new MealRecommendationRequest(null, EatingContext.HOME_RECOMMENDATION,
                RecommendationInputMode.BY_INGREDIENTS, List.of(new MealRecommendationRequest.IngredientInput(null, "beans")),
                MealType.DINNER, 5);
        var result = service.recommend(userId, request);
        assertEquals(recipeId, result.candidates().getFirst().recipeId());
        assertEquals(new BigDecimal("1.0000"), result.candidates().getFirst().ingredientCoverage());
        assertTrue(result.candidates().getFirst().missingIngredients().isEmpty());
        assertEquals(0, context.getBean(FoodAnalysisRepository.class).count());
        tx.executeWithoutResult(status -> {
            Allergy allergy = Allergy.builder().code("BEANS").name("Beans").build(); em.persist(allergy);
            em.find(Food.class, ingredientFoodId).getAllergies().add(allergy);
            context.getBean(HealthProfileRepository.class).findByUserId(userId).orElseThrow().getAllergies().add(allergy);
        });
        assertTrue(service.recommend(userId, request).candidates().isEmpty());
        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.HOME_CUSTOM));
        assertTrue(analysis.assessment().hardConflict());
        assertTrue(analysis.actions().contains("EAT"));
        assertEquals(0, context.getBean(MealLogRepository.class).count());
    }

    @Test void measuredFoodPersistsAndLogsWithoutCreatingOrAdjustingARecipe() {
        var analyses = context.getBean(IFoodAnalysis.class);
        var analysis = analyses.analyze(userId, new FoodAnalysisRequest(null, EatingContext.HOME_CUSTOM,
                null, null, new BigDecimal("2"), ingredientFoodId, new BigDecimal("25"), gramId));

        assertEquals(new BigDecimal("100.0000"), analysis.nutrition().get("ENERGY").amount());
        assertNull(analysis.recipe().getId());
        assertFalse(analysis.actions().contains("ADJUST_RECIPE"));
        assertEquals(1, context.getBean(RecipeRepository.class).count());
        tx.executeWithoutResult(status -> {
            var persisted = em.find(FoodAnalysis.class, analysis.id());
            assertNull(persisted.getRecipe());
            assertEquals(ingredientFoodId, persisted.getFood().getId());
        });
        var restored = analyses.get(userId, analysis.id());
        assertEquals(new BigDecimal("25"), restored.recipe().getIngredients().getFirst().getQuantity());
        assertEquals(gramId, restored.recipe().getIngredients().getFirst().getUnit().getId());
        var rejected = assertThrows(GlobalException.class, () -> context.getBean(IRecipeAdjustment.class)
                .adjust(userId, analysis.id()));
        assertEquals(ErrorCode.CONFLICT, rejected.getErrorCode());

        var meal = context.getBean(IMealLog.class).eat(userId, new MealLogRequest(analysis.id(),
                UUID.randomUUID(), BigDecimal.ONE, MealType.SNACK, Instant.now().minusSeconds(60)));
        assertEquals(new BigDecimal("50.0000"), meal.nutrition().get("ENERGY").amount());
        assertEquals(new BigDecimal("50.0000"), context.getBean(IMealLog.class).dashboard(userId).totals().get("ENERGY").amount());
    }

    @Test void incompleteSafetyDataStillReportsRecordedAllergyConflicts() {
        tx.executeWithoutResult(status -> {
            Allergy allergy = Allergy.builder().code("BEANS").name("Beans").build(); em.persist(allergy);
            var ingredient = em.find(Food.class, ingredientFoodId);
            ingredient.setSafetyReviewed(false);
            ingredient.getAllergies().add(allergy);
            context.getBean(HealthProfileRepository.class).findByUserId(userId).orElseThrow().getAllergies().add(allergy);
        });
        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.HOME_CUSTOM));
        assertTrue(analysis.assessment().hardConflict());
        assertFalse(analysis.assessment().safetyComplete());
        assertNull(analysis.assessment().score());
        assertTrue(analysis.assessment().observations().stream().anyMatch(o -> o.code().equals("ALLERGY_CONFLICT")));
        assertTrue(analysis.assessment().observations().stream().anyMatch(o -> o.code().equals("SAFETY_DATA_INCOMPLETE")));
    }

    @Test void lowerNutrientReferencesAndUnconfiguredGoalsUseDeterministicAssessments() {
        var rules = context.getBean(NutrientRuleRepository.class);
        tx.executeWithoutResult(status -> {
            var rule = rules.findAll().getFirst();
            rule.setComparison(NutrientComparison.BELOW);
            rule.setReferencePerMeal(new BigDecimal("150"));
        });
        var analyses = context.getBean(IFoodAnalysis.class);
        var below = analyses.analyze(userId, request(EatingContext.HOME_CUSTOM));
        assertEquals(85, below.assessment().score());
        assertTrue(below.assessment().observations().stream().anyMatch(o -> o.code().equals("TEST_ENERGY") && o.scoreDelta() == -15));

        tx.executeWithoutResult(status -> rules.findAll().getFirst().setReferencePerMeal(new BigDecimal("100")));
        assertEquals(100, analyses.analyze(userId, request(EatingContext.HOME_CUSTOM)).assessment().score());
        rules.deleteAll();
        var unavailable = analyses.analyze(userId, request(EatingContext.HOME_CUSTOM));
        assertNull(unavailable.assessment().score());
        assertEquals(SuitabilityLevel.UNKNOWN, unavailable.assessment().level());
        assertTrue(unavailable.assessment().observations().stream().anyMatch(o -> o.code().equals("GOAL_RULES_UNAVAILABLE")));
    }

    @Test void canonicalEnergyAliasAndUnrelatedUnknownNutrientsDoNotBlockApplicableRules() {
        tx.executeWithoutResult(status -> {
            Nutrient energy = em.createQuery("select n from Nutrient n where n.code = 'ENERGY'", Nutrient.class)
                    .getSingleResult();
            energy.setCode("ENERGY_KCAL");
            Nutrient sugar = em.createQuery("select n from Nutrient n where n.code = 'SUGAR'", Nutrient.class)
                    .getSingleResult();
            sugar.setCode("ADDED_SUGAR");
            context.getBean(NutrientRuleRepository.class).findAll().getFirst().setNutrientCode("ENERGY_KCAL");
            MedicalCondition hypertension = MedicalCondition.builder().code("HYPERTENSION").name("Hypertension").build();
            em.persist(hypertension);
            context.getBean(HealthProfileRepository.class).findByUserId(userId).orElseThrow()
                    .getMedicalConditions().add(hypertension);
            NutrientRule sodiumRule = new NutrientRule();
            sodiumRule.setCode("HYPERTENSION_SODIUM");
            sodiumRule.setNutrientCode("SODIUM");
            sodiumRule.setUnit("mg");
            sodiumRule.setReferencePerMeal(new BigDecimal("5"));
            sodiumRule.setConditionCodes(Set.of("HYPERTENSION"));
            sodiumRule.setPenalty(25);
            sodiumRule.setReference("Synthetic hypertension threshold for integration testing");
            em.persist(sodiumRule);
        });

        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.HOME_CUSTOM));

        assertEquals(new BigDecimal("100.0000"), analysis.nutrition().get("ENERGY").amount());
        assertEquals(analysis.nutrition().get("ENERGY_KCAL"), analysis.nutrition().get("ENERGY"));
        assertEquals(DataConfidence.UNKNOWN, analysis.nutrition().get("SUGAR").confidence());
        assertEquals(new BigDecimal("10.0000"), analysis.nutrition().get("ADDED_SUGAR").amount());
        assertEquals(75, analysis.assessment().score());
        assertEquals(SuitabilityLevel.CONSIDER, analysis.assessment().level());
        assertTrue(analysis.assessment().observations().stream()
                .anyMatch(observation -> observation.code().equals("HYPERTENSION_SODIUM")
                        && new BigDecimal("10.0000").equals(observation.actual())));
        assertTrue(analysis.assessment().observations().stream()
                .anyMatch(observation -> observation.code().equals("NUTRITION_INCOMPLETE")));
        assertEquals(new BigDecimal("0.5"), analysis.recommendedServing().min());
        assertTrue(analysis.recommendedServing().reasonCodes().contains("HYPERTENSION_SODIUM"));
    }

    @Test void knownHealthRiskIsNotMaskedByAnotherApplicableUnknownNutrient() {
        tx.executeWithoutResult(status -> {
            Nutrient sugar = em.createQuery("select n from Nutrient n where n.code = 'SUGAR'", Nutrient.class)
                    .getSingleResult();
            sugar.setCode("ADDED_SUGAR");
            MedicalCondition hypertension = MedicalCondition.builder().code("HYPERTENSION").name("Hypertension").build();
            em.persist(hypertension);
            context.getBean(HealthProfileRepository.class).findByUserId(userId).orElseThrow()
                    .getMedicalConditions().add(hypertension);

            NutrientRule sodiumRule = new NutrientRule();
            sodiumRule.setCode("HYPERTENSION_SODIUM");
            sodiumRule.setNutrientCode("SODIUM");
            sodiumRule.setUnit("mg");
            sodiumRule.setReferencePerMeal(new BigDecimal("5"));
            sodiumRule.setConditionCodes(Set.of("HYPERTENSION"));
            sodiumRule.setPenalty(25);
            sodiumRule.setReference("Synthetic hypertension threshold for integration testing");
            em.persist(sodiumRule);

            NutrientRule sugarRule = new NutrientRule();
            sugarRule.setCode("HYPERTENSION_SUGAR");
            sugarRule.setNutrientCode("SUGAR");
            sugarRule.setUnit("g");
            sugarRule.setReferencePerMeal(new BigDecimal("5"));
            sugarRule.setConditionCodes(Set.of("HYPERTENSION"));
            sugarRule.setPenalty(15);
            sugarRule.setReference("Synthetic missing-nutrient rule for integration testing");
            em.persist(sugarRule);
        });

        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.HOME_CUSTOM));

        assertNull(analysis.assessment().score());
        assertEquals(SuitabilityLevel.CONSIDER, analysis.assessment().level());
        assertTrue(analysis.assessment().observations().stream()
                .anyMatch(observation -> observation.code().equals("HYPERTENSION_SODIUM")));
        assertTrue(analysis.assessment().observations().stream()
                .anyMatch(observation -> observation.code().equals("HYPERTENSION_SUGAR_UNKNOWN")));
        assertEquals(new BigDecimal("0.5"), analysis.recommendedServing().min());
        assertTrue(analysis.recommendedServing().reasonCodes().contains("HYPERTENSION_SODIUM"));
    }

    @Test void adjustmentsValidateReferencesRecalculateAndKeepOriginalRecipe() {
        var before = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.HOME_CUSTOM));
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString())).thenReturn(new AiDraft(
                "Bạn có thể thử giảm lượng nguyên liệu.", List.of(), "", List.of(new AiDraft.IngredientChange(ingredientId.toString(), new BigDecimal("50"))), 20));
        var service = context.getBean(IRecipeAdjustment.class);
        var result = service.adjust(userId, before.id());
        assertNotNull(result.id());
        assertNotEquals(recipeId, result.after().recipe().getId());
        assertEquals(new BigDecimal("50.0000"), result.after().nutrition().get("ENERGY").amount());
        assertEquals(new BigDecimal("100.0000"), result.before().nutrition().get("ENERGY").amount());
        assertEquals(result.after().id(), service.get(userId, result.id()).after().id());
        assertThrows(GlobalException.class, () -> service.get(otherUserId, result.id()));
        tx.executeWithoutResult(status -> {
            assertEquals(new BigDecimal("100.0000"), em.find(RecipeIngredient.class, ingredientId).getQuantity());
            assertEquals(userId, em.find(Recipe.class, result.after().recipe().getId()).getOwner().getId());
        });
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString())).thenReturn(new AiDraft(
                "Có thể điều chỉnh.", List.of(), "", List.of(new AiDraft.IngredientChange(UUID.randomUUID().toString(), BigDecimal.ONE)), 20));
        var rejected = service.adjust(userId, before.id());
        assertNull(rejected.after());
        assertEquals(AiStatus.UNAVAILABLE, rejected.ai().status());
        assertEquals(1, context.getBean(RecipeAdjustmentRepository.class).count());
    }

    @Test void chatConfirmationUsesPreviewSnapshotAndNeverRecordsConsumption() {
        var service = context.getBean(IAiConversation.class);
        UUID conversationId = service.create(userId, new AiConversationRequest("Bữa tối")).id();
        var preview = service.send(userId, conversationId,
                new AiMessageRequest("Tối nay tôi muốn nấu Đậu hấp nhé!", EatingContext.HOME_CUSTOM, null));
        assertTrue(preview.ai().cards().getFirst().requiresConfirmation());
        tx.executeWithoutResult(status -> {
            em.find(RecipeIngredient.class, ingredientId).setQuantity(new BigDecimal("999"));
            em.find(Recipe.class, recipeId).setName("Tên đã cập nhật");
        });
        assertThrows(GlobalException.class, () -> service.send(otherUserId, conversationId,
                new AiMessageRequest("có", null, null)));
        var confirmed = service.send(userId, conversationId, new AiMessageRequest("có", null, null));
        var card = confirmed.ai().cards().getFirst();
        assertFalse(card.requiresConfirmation());
        assertEquals("Đậu hấp", card.name());
        assertEquals(new BigDecimal("100.0000"), card.nutrition().get("ENERGY").amount());
        assertEquals(preview.ai().cards().getFirst().assessment(), card.assessment());
        assertEquals("", confirmed.ai().followUp());
        verify(context.getBean(IAiProvider.class), times(1)).generate(anyString(), anyString());
        assertEquals(4, context.getBean(AiMessageRepository.class).count());
        assertEquals(0, context.getBean(MealLogRepository.class).count());
        assertEquals(0, context.getBean(FoodAnalysisRepository.class).count());
        assertNull(context.getBean(AiConversationRepository.class).findById(conversationId).orElseThrow().getPendingCardSnapshot());
        var repeated = service.send(userId, conversationId, new AiMessageRequest("có", null, null));
        assertTrue(repeated.ai().cards().isEmpty());
    }

    @Test void pendingFactsSupportFollowUpsAndContextSwitchClearsThem() {
        var service = context.getBean(IAiConversation.class);
        UUID conversationId = service.create(userId, new AiConversationRequest("Bữa tối")).id();
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString())).thenThrow(new RuntimeException("offline"));
        var preview = service.send(userId, conversationId, new AiMessageRequest("Đậu hấp", null, null));
        assertEquals(AiStatus.UNAVAILABLE, preview.ai().status());
        assertFalse(preview.ai().cards().isEmpty());
        doReturn(new AiDraft("Bạn có thể cân nhắc.", List.of(), "", List.of(), 10))
                .when(context.getBean(IAiProvider.class)).generate(anyString(), anyString());
        service.send(userId, conversationId, new AiMessageRequest("Vì sao?", null, null));
        var captured = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(context.getBean(IAiProvider.class), times(2)).generate(anyString(), captured.capture());
        assertEquals("Đậu hấp", context.getBean(ObjectMapper.class).readTree(captured.getValue())
                .path("context").path("chatRecipe").path("dishName").asText());
        var switched = service.send(userId, conversationId, new AiMessageRequest("có", EatingContext.EATING_OUT, null));
        assertTrue(switched.ai().cards().isEmpty());
        var conversation = context.getBean(AiConversationRepository.class).findById(conversationId).orElseThrow();
        assertNull(conversation.getPendingCardSnapshot());
        assertEquals(EatingContext.EATING_OUT, conversation.getEatingContext());
    }

    @Test void delayedPreviewCannotOverwriteAConversationChangedWhileTheProviderRuns() {
        var service = context.getBean(IAiConversation.class);
        UUID conversationId = service.create(userId, new AiConversationRequest("Bữa tối")).id();
        var analysis = context.getBean(IFoodAnalysis.class).analyze(userId, request(EatingContext.EATING_OUT));
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString())).thenAnswer(call -> {
            // A newer turn updates memory while the older turn is waiting for the provider.
            context.getBean(ChatPersistenceService.class).remember(userId, conversationId, EatingContext.EATING_OUT, analysis.id());
            return new AiDraft("Bạn có thể cân nhắc.", List.of(), "", List.of(), 10);
        });

        var reply = service.send(userId, conversationId, new AiMessageRequest("Đậu hấp", EatingContext.HOME_CUSTOM, null));

        assertTrue(reply.ai().cards().isEmpty());
        var remembered = context.getBean(AiConversationRepository.class).findById(conversationId).orElseThrow();
        assertEquals(EatingContext.EATING_OUT, remembered.getEatingContext());
        assertEquals(analysis.id(), remembered.getLastAnalysisId());
        assertNull(remembered.getPendingCardSnapshot());
    }

    @Test void dishResolutionPrefersExactNamesAndAliasesAndRejectsAmbiguity() {
        tx.executeWithoutResult(status -> {
            Food dish = em.find(Recipe.class, recipeId).getFood();
            em.persist(FoodAlias.builder().food(dish).alias("Steamed beans").normalizedAlias("steamed beans").build());
            Food secondDish = Food.builder().name("Đậu hấp rau").normalizedName("dau hap rau").type(FoodType.DISH).build();
            em.persist(secondDish);
            em.persist(Recipe.builder().food(secondDish).name("Đậu hấp rau").sourceType(RecipeSourceType.DATASET).servings(1).build());
        });
        var data = context.getBean(MealDataService.class);
        assertEquals(recipeId, data.prepareChatRecipes(userId, "Đậu hấp", EatingContext.HOME_CUSTOM, 3)
                .getFirst().recipe().getId());
        assertEquals(recipeId, data.prepareChatRecipes(userId, "Steamed beans", EatingContext.HOME_CUSTOM, 3)
                .getFirst().recipe().getId());
        assertEquals(2, data.prepareChatRecipes(userId, "Đậu", EatingContext.HOME_CUSTOM, 3).size());
        assertTrue(data.prepareChatRecipes(userId, "100 g đậu", EatingContext.HOME_CUSTOM, 3).isEmpty());
        var failure = assertThrows(GlobalException.class, () -> context.getBean(IFoodAnalysis.class).analyze(userId,
                new FoodAnalysisRequest(null, EatingContext.HOME_CUSTOM, null, "Đậu", BigDecimal.ONE)));
        assertEquals(ErrorCode.CONFLICT, failure.getErrorCode());
    }

    @Test void naturalDishRequestReturnsCatalogChoicesWithRecipeDetailsInsteadOfEmptyCards() {
        List<UUID> choices = tx.execute(status -> {
            var ids = new ArrayList<UUID>();
            for (String name : List.of("Bún bò Huế", "Bún bò gân")) {
                var food = Food.builder().name(name).normalizedName(name.toLowerCase(Locale.ROOT))
                        .type(FoodType.DISH).imageUrl("https://example.test/bun-bo.jpg").build();
                em.persist(food);
                var recipe = Recipe.builder().food(food).name(name).servings(2).sourceType(RecipeSourceType.DATASET).build();
                recipe.getIngredients().add(RecipeIngredient.builder().recipe(recipe).food(em.find(Food.class, ingredientFoodId))
                        .quantity(new BigDecimal("100")).unit(em.find(Unit.class, gramId)).rawText("100 g đậu").build());
                em.persist(recipe);
                ids.add(recipe.getId());
            }
            return ids;
        });
        var service = context.getBean(IAiConversation.class);
        var conversation = service.create(userId, new AiConversationRequest("Nấu món ăn"));

        var reply = service.send(userId, conversation.id(), new AiMessageRequest(
                "hôm nay tôi muốn ăn bún bò và nấu tại nhà", null, null));

        assertEquals(2, reply.ai().cards().size());
        for (var card : reply.ai().cards()) {
            assertTrue(choices.contains(card.recipeId()));
            assertEquals("https://example.test/bun-bo.jpg", card.imageUrl());
            assertEquals(1, card.recipe().getIngredients().size());
            assertEquals(new BigDecimal("100.0000"), card.nutrition().get("ENERGY").amount());
            assertTrue(card.requiresConfirmation());
        }
        var prompt = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(context.getBean(IAiProvider.class)).generate(anyString(), prompt.capture());
        assertEquals(2, context.getBean(ObjectMapper.class).readTree(prompt.getValue())
                .path("context").path("chatRecipes").size());
        var selected = service.send(userId, conversation.id(), new AiMessageRequest("Xem công thức này", null, null,
                reply.ai().cards().getLast().recipeId()));
        assertEquals(1, selected.ai().cards().size());
        assertFalse(selected.ai().cards().getFirst().requiresConfirmation());
        verify(context.getBean(IAiProvider.class), times(1)).generate(anyString(), anyString());
        assertEquals(0, context.getBean(FoodAnalysisRepository.class).count());
        assertEquals(0, context.getBean(MealLogRepository.class).count());
    }

    @Test void ingredientChatUsesRecommendationFactsAndStillReturnsCardsWhenAiFails() {
        var service = context.getBean(IAiConversation.class);
        var conversation = service.create(userId, new AiConversationRequest("Nguyên liệu đang có"));
        when(context.getBean(IAiProvider.class).generate(anyString(), anyString())).thenThrow(new RuntimeException("offline"));

        var reply = service.send(userId, conversation.id(), new AiMessageRequest(
                "tôi muốn làm món có nguyên liệu là beans", null, null));

        assertEquals(AiStatus.UNAVAILABLE, reply.ai().status());
        assertEquals(1, reply.ai().cards().size());
        var card = reply.ai().cards().getFirst();
        assertEquals(recipeId, card.recipeId());
        assertEquals(new BigDecimal("1.0000"), card.ingredientCoverage());
        assertEquals(List.of("Đậu"), card.matchedIngredients());
        assertTrue(card.missingIngredients().isEmpty());
        assertEquals(1, card.recipe().getIngredients().size());
        assertEquals(1, card.recipe().getSteps().size());
        assertEquals(new BigDecimal("100.0000"), card.nutrition().get("ENERGY").amount());
        assertEquals(EatingContext.HOME_RECOMMENDATION, context.getBean(AiConversationRepository.class)
                .findById(conversation.id()).orElseThrow().getEatingContext());

        var unmatched = service.send(userId, conversation.id(), new AiMessageRequest("tôi có nguyên-liệu-không-tồn-tại", null, null));
        assertTrue(unmatched.ai().cards().isEmpty());
        assertNull(context.getBean(AiConversationRepository.class).findById(conversation.id()).orElseThrow().getPendingCardSnapshot());
        assertEquals(0, context.getBean(MealLogRepository.class).count());
    }

    @Test void exactIngredientNamesTakePrecedenceOverAmbiguousDatasetAliases() {
        tx.executeWithoutResult(status -> {
            var alternative = Food.builder().name("Nguyên liệu khác").normalizedName("nguyên liệu khác")
                    .type(FoodType.INGREDIENT).build();
            em.persist(alternative);
            em.persist(FoodAlias.builder().food(alternative).alias("Đậu").normalizedAlias("đậu").build());
            em.persist(FoodAlias.builder().food(alternative).alias("beans").normalizedAlias("beans").build());
        });
        var foods = context.getBean(FoodRepository.class);
        assertEquals(List.of(ingredientFoodId), foods.resolveIngredient("đậu").stream().map(Food::getId).toList());
        assertEquals(2, foods.resolveIngredient("beans").size());
        var service = context.getBean(IAiConversation.class);
        var conversation = service.create(userId, new AiConversationRequest("Nguyên liệu"));
        var reply = service.send(userId, conversation.id(), new AiMessageRequest("tôi có đậu", null, null));
        assertEquals(recipeId, reply.ai().cards().getFirst().recipeId());
    }

    @Test void openRecommendationChatUsesCatalogAndRespectsKnownAllergyConflicts() {
        var service = context.getBean(IAiConversation.class);
        var conversation = service.create(userId, new AiConversationRequest("Gợi ý món"));
        var reply = service.send(userId, conversation.id(), new AiMessageRequest("hôm nay ăn gì", null, null));
        assertEquals(recipeId, reply.ai().cards().getFirst().recipeId());
        tx.executeWithoutResult(status -> {
            var allergy = Allergy.builder().code("BEANS").name("Beans").build();
            em.persist(allergy);
            em.find(Food.class, ingredientFoodId).getAllergies().add(allergy);
            context.getBean(HealthProfileRepository.class).findByUserId(userId).orElseThrow().getAllergies().add(allergy);
        });
        assertTrue(service.send(userId, conversation.id(), new AiMessageRequest("tôi có beans", null, null)).ai().cards().isEmpty());
    }

    @Test void chatIncludesCatalogAllergiesWithoutSendingInternalIdsOrAccountCredentials() {
        UUID allergyId = tx.execute(status -> {
            Allergy allergy = Allergy.builder().code("PEANUT").name("Đậu phộng").build();
            em.persist(allergy);
            context.getBean(HealthProfileRepository.class).findByUserId(userId).orElseThrow().getAllergies().add(allergy);
            return allergy.getId();
        });
        var service = context.getBean(IAiConversation.class);
        UUID conversationId = service.create(userId, new AiConversationRequest("Bữa tối")).id();

        service.send(userId, conversationId, new AiMessageRequest("Gợi ý cho tôi", EatingContext.HOME_CUSTOM, null));

        var captured = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(context.getBean(IAiProvider.class)).generate(anyString(), captured.capture());
        String promptContext = captured.getValue();
        var allergies = context.getBean(ObjectMapper.class).readTree(promptContext).path("context").path("profile").path("allergies");
        assertEquals(1, allergies.size());
        assertEquals("PEANUT", allergies.get(0).path("code").asText());
        assertEquals("Đậu phộng", allergies.get(0).path("name").asText());
        for (String privateValue : List.of(userId.toString(), conversationId.toString(), allergyId.toString(),
                "client@example.test", "unused", "password", "allergyIds")) {
            assertFalse(promptContext.contains(privateValue), "AI context contains private value: " + privateValue);
        }
    }

    @Test void conversationsAreOwnedPersistedAndUseBoundedMemoryWithoutMeals() {
        var service = context.getBean(IAiConversation.class);
        UUID id = service.create(userId, new AiConversationRequest("Bữa tối")).id();
        service.send(userId, id, new AiMessageRequest("Tôi muốn nấu ăn", EatingContext.HOME_CUSTOM, null));
        var reply = service.send(userId, id, new AiMessageRequest("Gợi ý cho tôi", null, null));
        assertEquals(AiStatus.AVAILABLE, reply.ai().status());
        assertEquals(4, context.getBean(AiMessageRepository.class).count());
        assertThrows(GlobalException.class, () -> service.history(otherUserId, id, new HistoryRequest()));
        assertEquals(0, context.getBean(MealLogRepository.class).count());
        var captured = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(context.getBean(IAiProvider.class), times(2)).generate(anyString(), captured.capture());
        assertTrue(captured.getValue().contains("HOME_CUSTOM"));
        assertFalse(captured.getValue().contains("example.test"));
        assertFalse(captured.getValue().contains("password"));

        for (int index = 0; index < 6; index++) {
            service.send(userId, id, new AiMessageRequest("Tin tiếp theo " + index, null, null));
        }
        var bounded = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(context.getBean(IAiProvider.class), times(8)).generate(anyString(), bounded.capture());
        var recent = context.getBean(ObjectMapper.class).readTree(bounded.getValue()).path("context").path("recentMessages");
        assertEquals(12, recent.size());
        assertFalse(recent.toString().contains("Tôi muốn nấu ăn"));
        assertTrue(recent.toString().contains("Tin tiếp theo 4"));
        assertFalse(recent.toString().contains("Tin tiếp theo 5"));
        assertEquals(16, context.getBean(AiMessageRepository.class).count());
    }
}
