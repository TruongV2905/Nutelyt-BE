package com.nqt.nutelyt_be.dataimport;

import com.nqt.nutelyt_be.dataimport.config.DatasetImportProperties;
import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.dataimport.service.DatasetUnitSeeder;
import com.nqt.nutelyt_be.dataimport.service.RecipeDatasetImporter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

@Component
@Order(100)
@RequiredArgsConstructor
@Slf4j
public class DatasetImportRunner implements ApplicationRunner {
    private final DatasetImportProperties properties;
    private final DatasetUnitSeeder unitSeeder;
    private final RecipeDatasetImporter importer;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isImportEnabled()) {
            log.debug("Local food/recipe dataset importer is disabled");
            return;
        }

        Path basePath = properties.getBasePath().toAbsolutePath().normalize();
        Path ingredientFile = requiredFile(basePath, RecipeDatasetImporter.INGREDIENT_FILE);
        Path dishFile = requiredFile(basePath, RecipeDatasetImporter.DISH_FILE);

        log.info(
                "Starting local food/recipe dataset import: basePath={}, batchSize={}",
                basePath,
                properties.getBatchSize()
        );
        unitSeeder.seedMissingUnits();
        DatasetImportStatistics statistics = importer.importDatasets(ingredientFile, dishFile);
        log.info("Local food/recipe dataset import completed: {}", statistics);
    }

    private Path requiredFile(Path basePath, String fileName) {
        Path file = basePath.resolve(fileName).normalize();
        if (!file.startsWith(basePath) || !Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new IllegalStateException("Required dataset file is missing or unreadable: " + file);
        }
        return file;
    }
}
