package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.FoodAlias;
import com.nqt.nutelyt_be.entity.FoodNutrient;
import com.nqt.nutelyt_be.entity.Nutrient;
import com.nqt.nutelyt_be.entity.Unit;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.model.request.RecipeSearchRequest;
import com.nqt.nutelyt_be.specification.FoodSpecification;
import com.nqt.nutelyt_be.specification.RecipeSpecification;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.List;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoodRecipeSpecificationTest {
    @Test
    void searchesAliasesAndIngredientsWhileExcludingInactiveAndPrivateSources() {
        LocalContainerEntityManagerFactoryBean factory = entityManagerFactory();
        try {
            var emf = factory.getObject();
            assertNotNull(emf);
            var entityManager = SharedEntityManagerCreator.createSharedEntityManager(emf);
            var repositories = new JpaRepositoryFactory(entityManager);
            var foods = repositories.getRepository(FoodRepository.class);
            var aliases = repositories.getRepository(FoodAliasRepository.class);
            var recipes = repositories.getRepository(RecipeRepository.class);
            var ingredients = repositories.getRepository(RecipeIngredientRepository.class);
            var nutrients = repositories.getRepository(FoodNutrientRepository.class);
            var transactions = new TransactionTemplate(new JpaTransactionManager(emf));

            transactions.executeWithoutResult(status -> {
                Food dish = foods.save(Food.builder()
                        .name("Bún bò Huế")
                        .normalizedName("bun bo hue")
                        .type(FoodType.DISH)
                        .category("mon nuoc")
                        .isActive(true)
                        .build());
                Food salt = foods.save(Food.builder()
                        .name("Muối")
                        .normalizedName("muoi")
                        .type(FoodType.INGREDIENT)
                        .category("seasonings")
                        .isActive(true)
                        .build());
                Food hidden = foods.save(Food.builder()
                        .name("Hidden dish")
                        .normalizedName("hidden dish")
                        .type(FoodType.DISH)
                        .isActive(false)
                        .build());
                aliases.save(FoodAlias.builder()
                        .food(dish)
                        .alias("Spicy beef noodle soup")
                        .normalizedAlias("spicy beef noodle soup")
                        .build());

                Unit gram = Unit.builder().code("GRAM").name("Gram").symbol("g").build();
                Nutrient protein = Nutrient.builder().code("PROTEIN").name("Protein").unit("g").build();
                Nutrient inactive = Nutrient.builder().code("OLD").name("Old").unit("g").isActive(false).build();
                entityManager.persist(gram);
                entityManager.persist(protein);
                entityManager.persist(inactive);
                for (FoodNutrient fact : List.of(
                        FoodNutrient.builder().food(salt).nutrient(protein).build(),
                        FoodNutrient.builder().food(salt).nutrient(inactive).build(),
                        FoodNutrient.builder().food(hidden).nutrient(protein).build())) {
                    fact.setBasisUnit(gram);
                    fact.setBasisQuantity(new BigDecimal("100"));
                    fact.setAmount(BigDecimal.ZERO);
                    nutrients.save(fact);
                }
                var facts = nutrients.findAllByFoodIdInAndFoodIsActiveTrueAndNutrientIsActiveTrueOrderByNutrientCodeAsc(
                        List.of(salt.getId(), hidden.getId()));
                assertEquals(1, facts.size());
                assertEquals("PROTEIN", facts.getFirst().getNutrient().getCode());
                assertEquals("GRAM", facts.getFirst().getBasisUnit().getCode());

                Recipe datasetRecipe = recipes.save(Recipe.builder()
                        .food(dish)
                        .name("Bún bò truyền thống")
                        .sourceType(RecipeSourceType.DATASET)
                        .isActive(true)
                        .build());
                Recipe hiddenRecipe = recipes.save(Recipe.builder().food(hidden).name("Hidden recipe")
                        .sourceType(RecipeSourceType.ADMIN).build());
                assertTrue(recipes.findByIdAndIsActiveTrueAndFoodIsActiveTrueAndOwnerIsNullAndSourceTypeIn(
                        hiddenRecipe.getId(), RecipeSpecification.publicSources()).isEmpty());
                assertTrue(recipes.findByIdAndIsActiveTrueAndFoodIsActiveTrueAndOwnerIsNullAndSourceTypeIn(
                        datasetRecipe.getId(), RecipeSpecification.publicSources()).isPresent());
                recipes.save(Recipe.builder()
                        .food(dish)
                        .name("Bún bò riêng tư")
                        .sourceType(RecipeSourceType.USER)
                        .isActive(true)
                        .build());
                recipes.save(Recipe.builder()
                        .food(dish)
                        .name("Bún bò AI")
                        .sourceType(RecipeSourceType.AI)
                        .isActive(true)
                        .build());
                ingredients.save(RecipeIngredient.builder()
                        .recipe(datasetRecipe)
                        .food(salt)
                        .rawText("1 muỗng cà phê muối")
                        .displayOrder(1)
                        .build());
            });

            transactions.executeWithoutResult(status -> {
                FoodSearchRequest foodRequest = new FoodSearchRequest();
                foodRequest.setSearch("spicy beef");
                var foodResult = foods.findAll(
                        FoodSpecification.activeCatalog(foodRequest, "spicy beef"),
                        Pageable.unpaged()
                );
                assertEquals(1, foodResult.getTotalElements());
                assertEquals("Bún bò Huế", foodResult.getContent().getFirst().getName());

                RecipeSearchRequest recipeRequest = new RecipeSearchRequest();
                recipeRequest.setSearch("muoi");
                var recipeResult = recipes.findAll(
                        RecipeSpecification.publicCatalog(recipeRequest, "muoi", null),
                        Pageable.unpaged()
                );
                assertEquals(1, recipeResult.getTotalElements());
                assertEquals(RecipeSourceType.DATASET, recipeResult.getContent().getFirst().getSourceType());
                recipeRequest.setSearch(null);
                assertEquals(1, recipes.findAll(RecipeSpecification.publicCatalog(recipeRequest, null, null),
                        Pageable.unpaged()).getTotalElements());
                for (String literal : java.util.List.of("%", "_", "!")) {
                    foodRequest.setSearch(literal);
                    recipeRequest.setSearch(literal);
                    assertEquals(0, foods.findAll(FoodSpecification.activeCatalog(foodRequest, literal),
                            Pageable.unpaged()).getTotalElements());
                    assertEquals(0, recipes.findAll(RecipeSpecification.publicCatalog(recipeRequest, literal, null),
                            Pageable.unpaged()).getTotalElements());
                }
            });
        } finally {
            factory.destroy();
        }
    }

    private LocalContainerEntityManagerFactoryBean entityManagerFactory() {
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new DriverManagerDataSource(
                "jdbc:h2:mem:food-recipe-specification;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        ));
        factory.setPackagesToScan("com.nqt.nutelyt_be.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of(
                "hibernate.hbm2ddl.auto", "create-drop",
                "hibernate.jdbc.time_zone", "Asia/Ho_Chi_Minh"
        ));
        factory.afterPropertiesSet();
        return factory;
    }
}
