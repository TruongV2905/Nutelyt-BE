package com.nqt.nutelyt_be.dataimport.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;

@Configuration
@ConfigurationProperties(prefix = "app.dataset")
@Validated
@Getter
@Setter
public class DatasetImportProperties {
    private boolean importEnabled;

    @NotNull
    private Path basePath = Path.of("data/seed");

    @Min(1)
    private int batchSize = 500;
}
