package com.nqt.nutelyt_be.dataimport.service;

import com.nqt.nutelyt_be.dataimport.config.DatasetImportProperties;
import com.nqt.nutelyt_be.dataimport.model.DatasetImportStatistics;
import com.nqt.nutelyt_be.dataimport.model.DishKnowledgeImportData;
import com.nqt.nutelyt_be.dataimport.model.IngredientKnowledgeImportData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecipeDatasetImporter {
    public static final String INGREDIENT_FILE = "ingredient_knowledge_base.json";
    public static final String DISH_FILE = "dish_knowledge_base.json";

    private final ObjectMapper objectMapper;
    private final DatasetImportProperties properties;
    private final DatasetImportWriter writer;

    public DatasetImportStatistics importDatasets(Path ingredientFile, Path dishFile) {
        DatasetImportStatistics statistics = new DatasetImportStatistics();
        writer.resetCaches();

        streamArray(
                ingredientFile,
                IngredientKnowledgeImportData.class,
                IngredientKnowledgeImportData::id,
                IngredientKnowledgeImportData::nameVi,
                writer::writeIngredientBatch,
                statistics
        );
        streamArray(
                dishFile,
                DishKnowledgeImportData.class,
                DishKnowledgeImportData::id,
                DishKnowledgeImportData::nameVi,
                writer::writeDishBatch,
                statistics
        );
        return statistics;
    }

    private <T> void streamArray(
            Path file,
            Class<T> recordType,
            Function<T, String> externalId,
            Function<T, String> recordName,
            BiConsumer<List<T>, DatasetImportStatistics> batchWriter,
            DatasetImportStatistics statistics
    ) {
        List<T> batch = new ArrayList<>(properties.getBatchSize());
        String currentExternalId = null;
        String currentRecordName = null;
        ObjectReader recordReader = objectMapper.readerFor(recordType)
                .without(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        try (JsonParser parser = objectMapper.createParser(file)) {
            if (parser.nextToken() != JsonToken.START_ARRAY) {
                throw new IllegalStateException("Dataset root must be a JSON array: " + file);
            }

            JsonToken token;
            while ((token = parser.nextToken()) != JsonToken.END_ARRAY) {
                if (token != JsonToken.START_OBJECT) {
                    throw new IllegalStateException("Dataset array must contain JSON objects: " + file);
                }
                T record = recordReader.readValue(parser);
                currentExternalId = externalId.apply(record);
                currentRecordName = recordName.apply(record);
                batch.add(record);
                if (batch.size() == properties.getBatchSize()) {
                    writeBatch(
                            file,
                            currentExternalId,
                            currentRecordName,
                            batch,
                            batchWriter,
                            statistics
                    );
                    batch = new ArrayList<>(properties.getBatchSize());
                }
            }
            if (!batch.isEmpty()) {
                writeBatch(file, currentExternalId, currentRecordName, batch, batchWriter, statistics);
            }
        } catch (RuntimeException exception) {
            statistics.error();
            log.error(
                    "Dataset import failed: file={}, externalId={}, recordName={}, cause={}",
                    file,
                    currentExternalId,
                    currentRecordName,
                    exception.getMessage(),
                    exception
            );
            throw new IllegalStateException(
                    "Failed to import dataset file " + file
                            + " near external id " + currentExternalId,
                    exception
            );
        }
    }

    private <T> void writeBatch(
            Path file,
            String lastExternalId,
            String lastRecordName,
            List<T> batch,
            BiConsumer<List<T>, DatasetImportStatistics> batchWriter,
            DatasetImportStatistics statistics
    ) {
        try {
            batchWriter.accept(List.copyOf(batch), statistics);
        } catch (RuntimeException exception) {
            log.error(
                    "Dataset batch failed: file={}, lastExternalId={}, lastRecordName={}, records={}, cause={}",
                    file,
                    lastExternalId,
                    lastRecordName,
                    batch.size(),
                    exception.getMessage(),
                    exception
            );
            throw exception;
        }
    }
}
