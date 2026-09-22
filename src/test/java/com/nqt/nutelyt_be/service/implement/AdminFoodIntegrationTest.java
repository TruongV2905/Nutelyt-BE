package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.constant.FoodType;
import com.nqt.nutelyt_be.constant.RecipeSourceType;
import com.nqt.nutelyt_be.dataimport.service.FoodNameNormalizer;
import com.nqt.nutelyt_be.entity.Food;
import com.nqt.nutelyt_be.entity.Recipe;
import com.nqt.nutelyt_be.entity.RecipeIngredient;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.FoodMapper;
import com.nqt.nutelyt_be.model.request.AdminFoodRequest;
import com.nqt.nutelyt_be.model.request.AdminFoodSearchRequest;
import com.nqt.nutelyt_be.model.request.FoodSearchRequest;
import com.nqt.nutelyt_be.repository.FoodAliasRepository;
import com.nqt.nutelyt_be.repository.FoodRepository;
import com.nqt.nutelyt_be.repository.RecipeRepository;
import com.nqt.nutelyt_be.service.interfaces.IFood;
import com.nqt.nutelyt_be.service.interfaces.INutrition;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminFoodIntegrationTest {
    private AnnotationConfigApplicationContext context;
    private IFood service;

    @Configuration
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackages = "com.nqt.nutelyt_be.repository")
    @Import({FoodService.class, FoodNameNormalizer.class})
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

        @Bean
        FoodMapper foodMapper() { return Mappers.getMapper(FoodMapper.class); }

        @Bean
        INutrition nutrition() { return mock(INutrition.class); }
    }

    @BeforeEach
    void setup() {
        context = new AnnotationConfigApplicationContext(Config.class);
        service = context.getBean(IFood.class);
    }

    @AfterEach
    void close() { context.close(); }

    @Test
    void replacingAliasesRepeatedlyDoesNotViolateUniqueConstraintAndNullClearsAliases() {
        var request = request("Chicken", FoodType.INGREDIENT, "Chicken breast", "Poultry");
        var created = service.create(request);

        for (int attempt = 0; attempt < 3; attempt++) {
            var updated = service.update(created.getId(), request);
            assertEquals(List.of("Chicken breast", "Poultry"), updated.getAliases());
        }
        assertEquals(2, context.getBean(FoodAliasRepository.class).count());
        request.setAliases(List.of("New alias"));
        assertEquals(List.of("New alias"), service.update(created.getId(), request).getAliases());
        assertEquals(1, context.getBean(FoodAliasRepository.class).count());
        request.setAliases(null);
        assertTrue(service.update(created.getId(), request).getAliases().isEmpty());
        assertEquals(0, context.getBean(FoodAliasRepository.class).count());
    }

    @Test
    void failureAfterAliasReplacementRollsBackMetadataAndDeletedAliases() {
        var created = service.create(request("Original", FoodType.INGREDIENT, "Original alias"));
        INutrition nutrition = context.getBean(INutrition.class);
        when(nutrition.getAdminFoodNutrients(created.getId()))
                .thenThrow(new GlobalException(ErrorCode.DATA_INVALID, "simulated downstream read failure"));

        assertThrows(GlobalException.class, () -> service.update(created.getId(),
                request("Changed", FoodType.INGREDIENT, "Changed alias")));

        reset(nutrition);
        var restored = service.getAdminById(created.getId());
        assertEquals("Original", restored.getName());
        assertEquals(List.of("Original alias"), restored.getAliases());
        assertEquals(1, context.getBean(FoodAliasRepository.class).count());
    }

    @Test
    void adminSearchIncludesInactiveAndEscapesSearchWildcardsWhilePublicSearchStaysActive() {
        service.create(request("50% Egg", FoodType.INGREDIENT, "special _ alias"));
        var hidden = request("Hidden", FoodType.DISH);
        hidden.setIsActive(false);
        service.create(hidden);
        var search = new AdminFoodSearchRequest();

        assertEquals(2, service.searchAdmin(search).getMetadata().getTotalElements());
        assertEquals(1, service.search(new FoodSearchRequest()).getMetadata().getTotalElements());
        search.setIsActive(false);
        assertEquals("Hidden", service.searchAdmin(search).getData().getFirst().getName());
        search.setIsActive(null);
        search.setSearch("%");
        assertEquals(1, service.searchAdmin(search).getMetadata().getTotalElements());
        search.setSearch("_");
        assertEquals(1, service.searchAdmin(search).getMetadata().getTotalElements());
    }

    @Test
    void recipeReferencesPreventInvalidTypeChangesAndSurviveFoodSoftDeletion() {
        var output = service.create(request("Dish", FoodType.DISH));
        var ingredient = service.create(request("Ingredient", FoodType.INGREDIENT));
        EntityManager entityManager = context.getBean("entityManager", EntityManager.class);
        var transaction = new TransactionTemplate(context.getBean(JpaTransactionManager.class));
        transaction.executeWithoutResult(status -> {
            var recipe = Recipe.builder().food(entityManager.getReference(Food.class, output.getId()))
                    .name("Recipe").servings(1).sourceType(RecipeSourceType.ADMIN).build();
            recipe.getIngredients().add(RecipeIngredient.builder().recipe(recipe)
                    .food(entityManager.getReference(Food.class, ingredient.getId()))
                    .rawText("ingredient").build());
            entityManager.persist(recipe);
        });

        assertEquals(ErrorCode.CONFLICT, assertThrows(GlobalException.class,
                () -> service.update(output.getId(), request("Changed", FoodType.INGREDIENT))).getErrorCode());
        assertEquals(ErrorCode.CONFLICT, assertThrows(GlobalException.class,
                () -> service.update(ingredient.getId(), request("Changed", FoodType.BEVERAGE))).getErrorCode());
        assertEquals(FoodType.SEASONING,
                service.update(ingredient.getId(), request("Seasoning", FoodType.SEASONING)).getType());
        service.delete(output.getId());
        service.delete(output.getId());
        assertFalse(service.getAdminById(output.getId()).getIsActive());
        assertEquals(1, context.getBean(RecipeRepository.class).count());
        assertEquals(2, context.getBean(FoodRepository.class).count());
        assertTrue(service.updateStatus(output.getId(), true).getIsActive());
        assertNotNull(service.getById(output.getId()));
    }

    private AdminFoodRequest request(String name, FoodType type, String... aliases) {
        var request = new AdminFoodRequest();
        request.setName(name);
        request.setType(type);
        request.setAliases(List.of(aliases));
        return request;
    }
}
