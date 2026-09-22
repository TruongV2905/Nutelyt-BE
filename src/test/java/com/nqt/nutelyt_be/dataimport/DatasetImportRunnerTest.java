package com.nqt.nutelyt_be.dataimport;

import com.nqt.nutelyt_be.dataimport.config.DatasetImportProperties;
import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.dataimport.service.DatasetUnitSeeder;
import com.nqt.nutelyt_be.dataimport.service.RecipeDatasetImporter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DatasetImportRunnerTest {
    private Path tempDirectory;

    private final DatasetUnitSeeder seeder = mock(DatasetUnitSeeder.class);
    private final RecipeDatasetImporter importer = mock(RecipeDatasetImporter.class);

    @BeforeEach
    void createTempDirectory() throws Exception {
        tempDirectory = Files.createDirectories(
                Path.of("target", "test-data", "dataset-runner-" + UUID.randomUUID())
        );
    }

    @AfterEach
    void deleteTempDirectory() throws Exception {
        Files.deleteIfExists(tempDirectory.resolve(RecipeDatasetImporter.INGREDIENT_FILE));
        Files.deleteIfExists(tempDirectory.resolve(RecipeDatasetImporter.DISH_FILE));
        Files.deleteIfExists(tempDirectory);
    }

    @Test
    void doesNothingWhenImportIsDisabled() {
        DatasetImportProperties properties = new DatasetImportProperties();
        DatasetImportRunner runner = new DatasetImportRunner(properties, seeder, importer);

        runner.run(new DefaultApplicationArguments());

        verifyNoInteractions(seeder, importer);
    }

    @Test
    void failsBeforeDatabaseWritesWhenARequiredFileIsMissing() {
        DatasetImportProperties properties = enabledProperties();
        DatasetImportRunner runner = new DatasetImportRunner(properties, seeder, importer);

        assertThrows(IllegalStateException.class, () -> runner.run(new DefaultApplicationArguments()));
        verifyNoInteractions(seeder, importer);
    }

    @Test
    void validatesBothFilesThenSeedsUnitsAndImports() throws Exception {
        DatasetImportProperties properties = enabledProperties();
        Path ingredients = Files.writeString(
                tempDirectory.resolve(RecipeDatasetImporter.INGREDIENT_FILE),
                "[]"
        ).toAbsolutePath().normalize();
        Path dishes = Files.writeString(
                tempDirectory.resolve(RecipeDatasetImporter.DISH_FILE),
                "[]"
        ).toAbsolutePath().normalize();
        when(importer.importDatasets(ingredients, dishes)).thenReturn(new DatasetImportStatistics());
        DatasetImportRunner runner = new DatasetImportRunner(properties, seeder, importer);

        runner.run(new DefaultApplicationArguments());

        var order = inOrder(seeder, importer);
        order.verify(seeder).seedMissingUnits();
        order.verify(importer).importDatasets(ingredients, dishes);
    }

    private DatasetImportProperties enabledProperties() {
        DatasetImportProperties properties = new DatasetImportProperties();
        properties.setImportEnabled(true);
        properties.setBasePath(tempDirectory);
        return properties;
    }
}
