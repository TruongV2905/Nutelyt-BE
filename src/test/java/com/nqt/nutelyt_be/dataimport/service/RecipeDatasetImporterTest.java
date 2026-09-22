package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.dataimport.config.DatasetImportProperties;
import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.dataimport.model.DishKnowledgeImportData;
import com.nqt.nutelyt_be.dataimport.model.IngredientKnowledgeImportData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class RecipeDatasetImporterTest {
    private Path tempDirectory;

    @BeforeEach
    void createTempDirectory() throws Exception {
        tempDirectory = Files.createDirectories(
                Path.of("target", "test-data", "recipe-importer-" + UUID.randomUUID())
        );
    }

    @AfterEach
    void deleteTempDirectory() throws Exception {
        Files.deleteIfExists(tempDirectory.resolve(RecipeDatasetImporter.INGREDIENT_FILE));
        Files.deleteIfExists(tempDirectory.resolve(RecipeDatasetImporter.DISH_FILE));
        Files.deleteIfExists(tempDirectory);
    }

    @Test
    void streamsRealSchemasInConfiguredBatchesAndImportsIngredientsFirst() throws Exception {
        Path ingredientFile = tempDirectory.resolve(RecipeDatasetImporter.INGREDIENT_FILE);
        Files.writeString(ingredientFile, """
                [
                  {"id":"ingre1","name_vi":"Muối","name_normalized":"muoi","name_en":"Salt",
                   "category":"seasonings","synonyms":["muối biển"],"type":"ingredient"},
                  {"id":"ingre2","name_vi":"Đường","name_normalized":"duong","name_en":"Sugar",
                   "category":"seasonings","synonyms":[],"type":"ingredient"},
                  {"id":"ingre3","name_vi":"Tiêu","name_normalized":"tieu","name_en":"Pepper",
                   "category":"seasonings","synonyms":[],"type":"ingredient"}
                ]
                """);
        Path dishFile = tempDirectory.resolve(RecipeDatasetImporter.DISH_FILE);
        Files.writeString(dishFile, """
                [{"id":"dish1","name_vi":"Canh","name_normalized":"canh","category":"mon canh",
                  "ingredients":[{"ingredient_id":"ingre1","name_vi":"Muối","name_en":"Salt",
                    "quantity":1.0,"unit":"g","category":"seasonings","importance":1,
                    "name_normalized":"muoi"}],"type":"dish"}]
                """);

        DatasetImportProperties properties = new DatasetImportProperties();
        properties.setBatchSize(2);
        DatasetImportWriter writer = mock(DatasetImportWriter.class);
        RecipeDatasetImporter importer = new RecipeDatasetImporter(
                JsonMapper.builder().build(),
                properties,
                writer
        );

        DatasetImportStatistics statistics = importer.importDatasets(ingredientFile, dishFile);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<IngredientKnowledgeImportData>> ingredients = ArgumentCaptor.forClass(List.class);
        verify(writer, times(2)).writeIngredientBatch(ingredients.capture(), any());
        assertEquals(List.of(2, 1), ingredients.getAllValues().stream().map(List::size).toList());
        IngredientKnowledgeImportData first = ingredients.getAllValues().getFirst().getFirst();
        assertEquals("muoi", first.nameNormalized());
        assertEquals(List.of("muối biển"), first.synonyms());

        var order = inOrder(writer);
        order.verify(writer).resetCaches();
        order.verify(writer, times(2)).writeIngredientBatch(any(), any());
        order.verify(writer).writeDishBatch(any(), any());
        assertEquals(0, statistics.getErrors());
    }

    @Test
    void parsesAllRecordsFromRequiredLocalDatasetsWithoutLoadingEitherArrayAtOnce() {
        DatasetImportProperties properties = new DatasetImportProperties();
        properties.setBatchSize(500);
        DatasetImportWriter writer = mock(DatasetImportWriter.class);
        AtomicInteger ingredients = new AtomicInteger();
        AtomicInteger dishes = new AtomicInteger();
        AtomicInteger synonyms = new AtomicInteger();
        AtomicInteger dishIngredients = new AtomicInteger();
        doAnswer(invocation -> {
            List<IngredientKnowledgeImportData> batch = invocation.getArgument(0);
            ingredients.addAndGet(batch.size());
            batch.stream()
                    .filter(record -> record.synonyms() != null)
                    .forEach(record -> synonyms.addAndGet(record.synonyms().size()));
            return null;
        }).when(writer).writeIngredientBatch(any(), any());
        doAnswer(invocation -> {
            List<DishKnowledgeImportData> batch = invocation.getArgument(0);
            dishes.addAndGet(batch.size());
            batch.stream()
                    .filter(record -> record.ingredients() != null)
                    .forEach(record -> dishIngredients.addAndGet(record.ingredients().size()));
            return null;
        }).when(writer).writeDishBatch(any(), any());
        RecipeDatasetImporter importer = new RecipeDatasetImporter(
                JsonMapper.builder().build(),
                properties,
                writer
        );

        DatasetImportStatistics statistics = importer.importDatasets(
                Path.of("data", "seed", RecipeDatasetImporter.INGREDIENT_FILE),
                Path.of("data", "seed", RecipeDatasetImporter.DISH_FILE)
        );

        assertEquals(8_112, ingredients.get());
        assertEquals(10_741, dishes.get());
        assertEquals(11_836, synonyms.get());
        assertEquals(104_452, dishIngredients.get());
        assertEquals(0, statistics.getErrors());
        verify(writer, times(17)).writeIngredientBatch(any(), any());
        verify(writer, times(22)).writeDishBatch(any(), any());
    }
}
