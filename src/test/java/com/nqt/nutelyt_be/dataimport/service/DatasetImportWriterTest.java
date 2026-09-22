package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.dataimport.model.DishKnowledgeImportData;
import com.nqt.nutelyt_be.dataimport.model.DishKnowledgeIngredientImportData;
import com.nqt.nutelyt_be.dataimport.model.IngredientKnowledgeImportData;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.RecipeIngredientRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import com.nqt.nutelyt_be.repository.UnitRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DatasetImportWriterTest {
    @Test
    void repeatedImportIsIdempotentAndNeverChangesUserRecipes() {
        LocalContainerEntityManagerFactoryBean factory = entityManagerFactory();
        try {
            EntityManagerFactory emf = factory.getObject();
            assertNotNull(emf);
            EntityManager entityManager = SharedEntityManagerCreator.createSharedEntityManager(emf);
            JpaRepositoryFactory repositories = new JpaRepositoryFactory(entityManager);
            FoodRepository foods = repositories.getRepository(FoodRepository.class);
            FoodAliasRepository aliases = repositories.getRepository(FoodAliasRepository.class);
            UnitRepository units = repositories.getRepository(UnitRepository.class);
            RecipeRepository recipes = repositories.getRepository(RecipeRepository.class);
            RecipeIngredientRepository recipeIngredients = repositories.getRepository(RecipeIngredientRepository.class);
            JpaTransactionManager transactionManager = new JpaTransactionManager(emf);
            TransactionTemplate transactions = new TransactionTemplate(transactionManager);
            FoodNameNormalizer normalizer = new FoodNameNormalizer();
            UnitResolver unitResolver = new UnitResolver(units, normalizer);
            DatasetUnitSeeder unitSeeder = new DatasetUnitSeeder(units, unitResolver);
            DatasetImportWriter writer = new DatasetImportWriter(
                    foods,
                    aliases,
                    recipes,
                    recipeIngredients,
                    unitResolver,
                    normalizer,
                    entityManager,
                    transactionManager
            );

            transactions.executeWithoutResult(status -> unitSeeder.seedMissingUnits());
            IngredientKnowledgeImportData salt = new IngredientKnowledgeImportData(
                    "ingre1",
                    "Muối",
                    "Salt",
                    "muoi",
                    "seasonings",
                    List.of("muối biển"),
                    "ingredient"
            );
            DishKnowledgeImportData soup = new DishKnowledgeImportData(
                    "dish1",
                    "Canh rau",
                    "canh rau",
                    "mon canh",
                    List.of(new DishKnowledgeIngredientImportData(
                            "ingre1",
                            "Muối",
                            "Salt",
                            BigDecimal.ONE,
                            "g",
                            "seasonings",
                            1,
                            "muoi"
                    )),
                    "dish"
            );

            importRecords(writer, salt, soup);
            // A second batch reuses cached unit/source identifiers after the first persistence context was cleared.
            writer.writeDishBatch(List.of(soup), new DatasetImportStatistics());
            transactions.executeWithoutResult(status -> {
                Recipe datasetRecipe = recipes.findBySourceTypeAndSourceNameAndSourceExternalId(
                        RecipeSourceType.DATASET,
                        DatasetImportWriter.SOURCE_NAME,
                        "dish1"
                ).orElseThrow();
                Recipe userRecipe = recipes.save(Recipe.builder()
                        .food(datasetRecipe.getFood())
                        .name("My canh rau")
                        .sourceType(RecipeSourceType.USER)
                        .isActive(true)
                        .build());
                recipeIngredients.save(RecipeIngredient.builder()
                        .recipe(userRecipe)
                        .food(datasetRecipe.getFood())
                        .rawText("custom ingredient")
                        .displayOrder(1)
                        .build());
            });

            importRecords(writer, salt, soup);

            transactions.executeWithoutResult(status -> {
                assertEquals(2, foods.count());
                assertEquals(2, aliases.count());
                assertEquals(9, units.count());
                assertEquals(2, recipes.count());
                assertEquals(2, recipeIngredients.count());
                Recipe userRecipe = recipes.findAll().stream()
                        .filter(recipe -> recipe.getSourceType() == RecipeSourceType.USER)
                        .findFirst()
                        .orElseThrow();
                List<RecipeIngredient> userIngredients =
                        recipeIngredients.findAllByRecipeIdOrderByDisplayOrderAsc(userRecipe.getId());
                assertEquals(1, userIngredients.size());
                assertEquals("custom ingredient", userIngredients.getFirst().getRawText());
            });
        } finally {
            factory.destroy();
        }
    }

    private void importRecords(
            DatasetImportWriter writer,
            IngredientKnowledgeImportData ingredient,
            DishKnowledgeImportData dish
    ) {
        writer.resetCaches();
        DatasetImportStatistics statistics = new DatasetImportStatistics();
        writer.writeIngredientBatch(List.of(ingredient), statistics);
        writer.writeDishBatch(List.of(dish), statistics);
    }

    private LocalContainerEntityManagerFactoryBean entityManagerFactory() {
        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(new DriverManagerDataSource(
                "jdbc:h2:mem:dataset-import;MODE=MySQL;DB_CLOSE_DELAY=-1",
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
