package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.request.AdminRecipeRequest;
import com.nqt.nutelyt_be.model.request.AdminRecipeSearchRequest;
import com.nqt.nutelyt_be.model.request.CatalogStatusRequest;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.model.response.AdminRecipeResponse;
import com.nqt.nutelyt_be.service.interfaces.IRecipe;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AdminRecipeServiceIntegrationTest {
    private AnnotationConfigApplicationContext context;
    private EntityManager entityManager;
    private TransactionTemplate transaction;
    private IRecipe service;
    private UUID dishId, ingredientId, seasoningId, unitId, userId;

    @TestConfiguration
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackages = "com.nqt.nutelyt_be.repository")
    @ComponentScan(basePackages = "com.nqt.nutelyt_be.mapper")
    @Import({RecipeService.class, NutritionService.class, FoodNameNormalizer.class})
    static class Config {
        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory() {
            var factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(new DriverManagerDataSource(
                    "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
            factory.setPackagesToScan("com.nqt.nutelyt_be.entity");
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "create-drop"));
            return factory;
        }

        @Bean
        JpaTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }

        @Bean
        EntityManager entityManager(EntityManagerFactory factory) {
            return SharedEntityManagerCreator.createSharedEntityManager(factory);
        }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigApplicationContext(Config.class);
        entityManager = context.getBean("entityManager", EntityManager.class);
        transaction = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
        service = context.getBean(IRecipe.class);
        transaction.executeWithoutResult(status -> {
            var unit = Unit.builder().code("GRAM").name("Gram").symbol("g").build();
            entityManager.persist(unit);
            unitId = unit.getId();
            var dish = Food.builder().name("Đậu hấp").normalizedName("đậu hấp").type(FoodType.DISH).build();
            var ingredient = Food.builder().name("Đậu").normalizedName("đậu").type(FoodType.INGREDIENT).build();
            var seasoning = Food.builder().name("Muối").normalizedName("muối").type(FoodType.SEASONING).build();
            entityManager.persist(dish);
            entityManager.persist(ingredient);
            entityManager.persist(seasoning);
            dishId = dish.getId();
            ingredientId = ingredient.getId();
            seasoningId = seasoning.getId();
            var nutrient = Nutrient.builder().code("ENERGY").name("Energy").unit("kcal").build();
            entityManager.persist(nutrient);
            entityManager.persist(FoodNutrient.builder().food(ingredient).nutrient(nutrient)
                    .amount(new BigDecimal("200")).basisQuantity(new BigDecimal("100")).basisUnit(unit).build());
            var user = User.builder().email("recipe-owner@example.test").password("unused").fullName("Recipe owner")
                    .gender(Gender.MALE).role(Role.CLIENT).build();
            entityManager.persist(user);
            userId = user.getId();
        });
    }

    @AfterEach
    void close() {
        if (context != null) context.close();
    }

    @Test
    void createsAndRepeatedlyReplacesRecipeWhilePreservingImportedIdentityAndHistoricalSnapshot() {
        AdminRecipeResponse created = service.create(request("Đậu hấp", "100", null,
                List.of(new AdminRecipeRequest.StepInput("Hấp đậu"), new AdminRecipeRequest.StepInput("Dọn món"))));

        assertEquals(RecipeSourceType.ADMIN, created.getSourceType());
        assertTrue(created.getIsActive());
        assertEquals(dishId, created.getFood().getId());
        assertEquals("100 g Đậu", created.getIngredients().getFirst().getRawText());
        assertFalse(created.getIngredients().getFirst().getOptional());
        assertEquals(1, created.getIngredients().getFirst().getDisplayOrder());
        assertEquals(List.of(1, 2), created.getSteps().stream().map(step -> step.getStepNumber()).toList());
        assertEquals(new BigDecimal("100.0000"), created.getNutrition().getNutrients().getFirst().getPerServingAmount());
        assertEquals(created.getId(), service.getById(created.getId()).getId());
        UUID oldIngredientId = created.getIngredients().getFirst().getId();
        List<UUID> oldStepIds = created.getSteps().stream().map(step -> step.getId()).toList();

        UUID analysisId = transaction.execute(status -> {
            Recipe recipe = entityManager.find(Recipe.class, created.getId());
            assertNull(recipe.getOwner());
            recipe.setSourceType(RecipeSourceType.DATASET);
            recipe.setSourceName("test-import");
            recipe.setSourceExternalId("external-recipe");
            var analysis = FoodAnalysis.builder().user(entityManager.find(User.class, userId))
                    .food(recipe.getFood()).recipe(recipe).usageType(FoodUsageType.COOKING)
                    .resultSnapshot("{\"historical\":\"unchanged\"}").build();
            entityManager.persist(analysis);
            return analysis.getId();
        });

        var updated = service.update(created.getId(), request("Đậu hấp mới", "50", null,
                List.of(new AdminRecipeRequest.StepInput("Hấp lượng đậu mới"))));
        assertEquals("Đậu hấp mới", updated.getName());
        assertEquals(RecipeSourceType.DATASET, updated.getSourceType());
        assertEquals("test-import", updated.getSourceName());
        assertEquals("external-recipe", updated.getSourceExternalId());
        assertEquals(new BigDecimal("50.0000"), updated.getNutrition().getNutrients().getFirst().getPerServingAmount());

        var replacedAgain = service.update(created.getId(), request("Đậu hấp lần nữa", "25", null,
                List.of(new AdminRecipeRequest.StepInput("Chuẩn bị"), new AdminRecipeRequest.StepInput("Nấu"))));
        assertEquals(List.of(1, 2), replacedAgain.getSteps().stream().map(step -> step.getStepNumber()).toList());
        assertEquals(new BigDecimal("25.0000"), replacedAgain.getNutrition().getNutrients().getFirst().getPerServingAmount());
        transaction.executeWithoutResult(status -> {
            assertNull(entityManager.find(RecipeIngredient.class, oldIngredientId));
            oldStepIds.forEach(id -> assertNull(entityManager.find(RecipeStep.class, id)));
            assertEquals(1L, entityManager.createQuery("select count(i) from RecipeIngredient i", Long.class).getSingleResult());
            assertEquals(2L, entityManager.createQuery("select count(s) from RecipeStep s", Long.class).getSingleResult());
            var analysis = entityManager.find(FoodAnalysis.class, analysisId);
            assertEquals(created.getId(), analysis.getRecipe().getId());
            assertEquals("{\"historical\":\"unchanged\"}", analysis.getResultSnapshot());
        });
    }

    @Test
    void failureAfterRemovingChildrenRollsBackTheWholeReplacement() {
        var created = service.create(request("Before", "100", null,
                List.of(new AdminRecipeRequest.StepInput("Original instruction"))));
        UUID ingredientBefore = created.getIngredients().getFirst().getId();
        UUID stepBefore = created.getSteps().getFirst().getId();
        // Bypass HTTP validation deliberately to force a database failure after the delete flush.
        var invalid = request("After", "50", null,
                List.of(new AdminRecipeRequest.StepInput("x".repeat(5001))));

        assertThrows(RuntimeException.class, () -> service.update(created.getId(), invalid));

        var unchanged = service.getAdminById(created.getId());
        assertEquals("Before", unchanged.getName());
        assertEquals(ingredientBefore, unchanged.getIngredients().getFirst().getId());
        assertEquals(stepBefore, unchanged.getSteps().getFirst().getId());
        assertEquals("Original instruction", unchanged.getSteps().getFirst().getInstruction());
        assertEquals(new BigDecimal("100.0000"), unchanged.getIngredients().getFirst().getQuantity());
    }

    @Test
    void softDeleteStatusAndInactiveFoodRemainVisibleOnlyToAdminCatalog() {
        var created = service.create(request("Visible", "100", null, null));
        assertTrue(created.getSteps().isEmpty());
        service.delete(created.getId());
        service.delete(created.getId());
        assertFalse(service.getAdminById(created.getId()).getIsActive());
        assertNotFound(() -> service.getById(created.getId()));
        assertTrue(service.search(new RecipeSearchRequest()).getData().isEmpty());
        var inactive = new AdminRecipeSearchRequest();
        inactive.setIsActive(false);
        inactive.setFoodId(dishId);
        assertEquals(List.of(created.getId()), service.searchAdmin(inactive).getData().stream().map(recipe -> recipe.getId()).toList());
        var preserved = service.update(created.getId(), request("Still inactive", "50", null, List.of()));
        assertFalse(preserved.getIsActive());
        assertEquals(1, preserved.getIngredients().size());

        assertTrue(service.updateStatus(created.getId(), new CatalogStatusRequest(true)).getIsActive());
        assertEquals(created.getId(), service.getById(created.getId()).getId());
        transaction.executeWithoutResult(status -> entityManager.find(Food.class, dishId).setIsActive(false));
        assertNotFound(() -> service.getById(created.getId()));
        var all = new AdminRecipeSearchRequest();
        assertEquals(1, service.searchAdmin(all).getData().size());
        assertEquals(created.getId(), service.getAdminById(created.getId()).getId());
    }

    @Test
    void adminCannotReadOrMutatePrivateOrNonCatalogRecipes() {
        List<UUID> hidden = transaction.execute(status -> {
            Recipe userRecipe = persistRecipe(RecipeSourceType.USER, true);
            Recipe aiRecipe = persistRecipe(RecipeSourceType.AI, true);
            Recipe ownerlessAiRecipe = persistRecipe(RecipeSourceType.AI, false);
            Recipe ownedAdminRecipe = persistRecipe(RecipeSourceType.ADMIN, true);
            return List.of(userRecipe.getId(), aiRecipe.getId(), ownerlessAiRecipe.getId(), ownedAdminRecipe.getId());
        });
        assertTrue(service.searchAdmin(new AdminRecipeSearchRequest()).getData().isEmpty());
        for (UUID id : hidden) {
            assertNotFound(() -> service.getAdminById(id));
            assertNotFound(() -> service.update(id, request("Replacement", "50", null, List.of())));
            assertNotFound(() -> service.updateStatus(id, new CatalogStatusRequest(false)));
            assertNotFound(() -> service.delete(id));
        }
        transaction.executeWithoutResult(status -> hidden.forEach(id -> assertTrue(entityManager.find(Recipe.class, id).getIsActive())));
    }

    @Test
    void validatesReferencedFoodsAndUnitsBeforeChangingExistingRecipe() {
        var created = service.create(request("Before", "100", null, List.of()));
        var wrongDish = new AdminRecipeRequest(ingredientId, "Invalid dish", null, 1, null, null,
                List.of(ingredient(ingredientId, "50", unitId)), List.of());
        assertInvalid(() -> service.update(created.getId(), wrongDish));
        var wrongIngredient = new AdminRecipeRequest(dishId, "Invalid ingredient", null, 1, null, null,
                List.of(ingredient(dishId, "50", unitId)), List.of());
        assertInvalid(() -> service.update(created.getId(), wrongIngredient));
        var missingUnit = new AdminRecipeRequest(dishId, "Invalid unit", null, 1, null, null,
                List.of(ingredient(ingredientId, "50", UUID.randomUUID())), List.of());
        assertInvalid(() -> service.create(missingUnit));
        transaction.executeWithoutResult(status -> entityManager.find(Unit.class, unitId).setIsActive(false));
        assertInvalid(() -> service.update(created.getId(), request("Inactive unit", "50", null, List.of())));
        assertEquals("Before", service.getAdminById(created.getId()).getName());
        transaction.executeWithoutResult(status -> {
            entityManager.find(Unit.class, unitId).setIsActive(true);
            entityManager.find(Food.class, ingredientId).setIsActive(false);
        });
        assertInvalid(() -> service.update(created.getId(), request("Inactive food", "50", null, List.of())));
        var validSeasoning = new AdminRecipeRequest(dishId, "With seasoning", null, 1, null, false,
                List.of(ingredient(seasoningId, "0", unitId)), List.of());
        var response = service.create(validSeasoning);
        assertFalse(response.getIsActive());
        assertEquals(seasoningId, response.getIngredients().getFirst().getFood().getId());
    }

    private Recipe persistRecipe(RecipeSourceType source, boolean owned) {
        var recipe = Recipe.builder().food(entityManager.find(Food.class, dishId)).name(source.name()).servings(1)
                .sourceType(source).owner(owned ? entityManager.find(User.class, userId) : null).build();
        entityManager.persist(recipe);
        return recipe;
    }

    private AdminRecipeRequest request(String name, String quantity, Boolean active, List<AdminRecipeRequest.StepInput> steps) {
        return new AdminRecipeRequest(dishId, name, "Recipe description", 2, "https://example.test/recipe", active,
                List.of(ingredient(ingredientId, quantity, unitId)), steps);
    }

    private AdminRecipeRequest.IngredientInput ingredient(UUID foodId, String quantity, UUID measureId) {
        return new AdminRecipeRequest.IngredientInput(foodId, new BigDecimal(quantity), measureId, null,
                IngredientRole.MAIN, null, null);
    }

    private void assertNotFound(org.junit.jupiter.api.function.Executable action) {
        assertEquals(ErrorCode.NOT_FOUND, assertThrows(GlobalException.class, action).getErrorCode());
    }

    private void assertInvalid(org.junit.jupiter.api.function.Executable action) {
        assertEquals(ErrorCode.DATA_INVALID, assertThrows(GlobalException.class, action).getErrorCode());
    }
}
