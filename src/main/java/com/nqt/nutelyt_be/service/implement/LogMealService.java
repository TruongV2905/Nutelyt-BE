package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.LogMealProperties;
import com.nqt.nutelyt_be.constant.DataConfidence;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.model.response.NutrientValue;
import com.nqt.nutelyt_be.service.interfaces.ILogMeal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Slf4j
public class LogMealService implements ILogMeal {
    private static final Set<String> SUPPORTED_IMAGE_TYPES = Set.of("image/jpeg", "image/png");
    private static final Map<String, String> NUTRIENT_CODES = Map.ofEntries(
            Map.entry("ENERC_KCAL", "ENERGY"), Map.entry("CALORIES", "ENERGY"), Map.entry("ENERGY", "ENERGY"),
            Map.entry("PROCNT", "PROTEIN"), Map.entry("PROTEIN", "PROTEIN"),
            Map.entry("CHOCDF", "CARBOHYDRATE"), Map.entry("CHOCDF_NET", "CARBOHYDRATE"),
            Map.entry("CARBS", "CARBOHYDRATE"), Map.entry("CARBOHYDRATE", "CARBOHYDRATE"),
            Map.entry("FAT", "FAT"), Map.entry("FATS", "FAT"), Map.entry("TOTAL_FAT", "FAT"),
            Map.entry("SUGAR", "SUGAR"), Map.entry("SUGARS", "SUGAR"),
            Map.entry("NA", "SODIUM"), Map.entry("SODIUM", "SODIUM"),
            Map.entry("FIBTG", "FIBER"), Map.entry("FIBER", "FIBER"));
    private static final Map<String, String> DEFAULT_UNITS = Map.of(
            "ENERGY", "kcal", "PROTEIN", "g", "CARBOHYDRATE", "g", "FAT", "g",
            "SUGAR", "g", "SODIUM", "mg", "FIBER", "g");

    private final LogMealProperties properties;
    private final RestClient client;

    public LogMealService(LogMealProperties properties, @Qualifier("logMealRestClient") RestClient client) {
        this.properties = properties;
        this.client = client;
    }

    @Override
    public Result analyze(MultipartFile image) {
        properties.requireConfigured();
        validateImage(image);
        return execute("automatic-analysis", () -> {
            JsonNode recognition = recognizeImage(image);
            long imageId = imageId(recognition);
            JsonNode ingredients = postImageId("/nutrition/recipe/ingredients", imageId);
            JsonNode nutrition = postImageId("/nutrition/recipe/nutritionalInfo", imageId);
            return toResult(imageId, recognition, ingredients, nutrition);
        });
    }

    @Override
    public Recognition recognize(MultipartFile image) {
        properties.requireConfigured();
        validateImage(image);
        return execute("recognition", () -> toRecognition(recognizeImage(image)));
    }

    @Override
    public IngredientResult confirmRecognizedDishes(Recognition recognition) {
        properties.requireConfigured();
        if (recognition == null || recognition.items() == null || recognition.items().isEmpty())
            throw new GlobalException(ErrorCode.DATA_INVALID, "No recognized dish is available to confirm");
        return execute("dish-confirmation", () -> {
            confirmDishes(recognition);
            JsonNode ingredients = postImageId("/nutrition/recipe/ingredients", recognition.imageId());
            List<Ingredient> values = readIngredients(ingredients);
            if (values.isEmpty())
                throw new GlobalException(ErrorCode.DATA_INVALID, "LogMeal could not determine ingredients for this image");
            String dishName = readDishName(ingredients);
            return new IngredientResult(recognition.imageId(),
                    "Món ăn nhận diện từ ảnh".equals(dishName) ? recognition.dishName() : dishName, values);
        });
    }

    @Override
    public Result analyzeConfirmedIngredients(IngredientResult confirmed, List<Ingredient> ingredients) {
        properties.requireConfigured();
        if (confirmed == null || ingredients == null || ingredients.isEmpty())
            throw new GlobalException(ErrorCode.DATA_INVALID, "Confirmed ingredients are required");
        return execute("ingredient-confirmation", () -> {
            confirmIngredients(confirmed.imageId(), ingredients);
            JsonNode nutrition = postImageId("/nutrition/recipe/nutritionalInfo", confirmed.imageId());
            Map<String, NutrientValue> nutrients = readNutrients(nutrition);
            if (nutrients.isEmpty())
                throw new GlobalException(ErrorCode.DATA_INVALID, "LogMeal could not determine nutrition for these amounts");
            return new Result(confirmed.imageId(), confirmed.dishName(), List.copyOf(ingredients), Map.copyOf(nutrients));
        });
    }

    private JsonNode recognizeImage(MultipartFile image) throws IOException {
        String filename = image.getOriginalFilename() == null || image.getOriginalFilename().isBlank()
                ? "meal-image" : image.getOriginalFilename();
        ByteArrayResource resource = new ByteArrayResource(image.getBytes()) {
            @Override public String getFilename() { return filename; }
        };
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(image.getContentType()));
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", new HttpEntity<>(resource, partHeaders));
        return requireBody(client.post().uri(uri -> uri.path("/image/segmentation/complete")
                        .queryParam("language", properties.getLanguage()).build())
                .headers(headers -> headers.setBearerAuth(properties.getApiToken()))
                .contentType(MediaType.MULTIPART_FORM_DATA).body(body).retrieve().body(JsonNode.class));
    }

    private JsonNode postImageId(String path, long imageId) {
        return postJson(path, Map.of("imageId", imageId));
    }

    private JsonNode postJson(String path, Object body) {
        return requireBody(client.post().uri(uri -> uri.path(path).queryParam("language", properties.getLanguage()).build())
                .headers(headers -> headers.setBearerAuth(properties.getApiToken()))
                .contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().body(JsonNode.class));
    }

    private JsonNode requireBody(JsonNode body) {
        if (body == null || !body.isObject())
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal returned an invalid response");
        return body;
    }

    private long imageId(JsonNode recognition) {
        JsonNode value = firstPresent(recognition, "imageId", "image_id");
        if (value == null || !value.isNumber())
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal did not return an image id");
        return value.longValue();
    }

    private Recognition toRecognition(JsonNode root) {
        List<FoodItem> items = new ArrayList<>();
        JsonNode segments = root.path("segmentation_results");
        if (segments.isArray()) {
            int fallbackPosition = 1;
            for (JsonNode segment : segments) {
                String position = position(segment, Integer.toString(fallbackPosition++));
                List<Candidate> candidates = readCandidates(segment.path("recognition_results"));
                if (!candidates.isEmpty()) items.add(new FoodItem(position, candidates));
            }
        }
        if (items.isEmpty()) {
            List<Candidate> candidates = readCandidates(root.path("recognition_results"));
            if (!candidates.isEmpty()) items.add(new FoodItem("1", candidates));
        }
        if (items.isEmpty())
            throw new GlobalException(ErrorCode.DATA_INVALID, "LogMeal could not recognize a dish in this image");
        String dishName = items.stream().map(item -> item.candidates().getFirst().name())
                .distinct().reduce((left, right) -> left + " + " + right).orElse("Món ăn nhận diện từ ảnh");
        return new Recognition(imageId(root), dishName, List.copyOf(items));
    }

    private List<Candidate> readCandidates(JsonNode values) {
        if (!values.isArray()) return List.of();
        List<Candidate> result = new ArrayList<>();
        for (JsonNode value : values) {
            JsonNode id = firstPresent(value, "id", "class_id", "classId");
            String name = text(value, "name", "foodName");
            if (id == null || !id.isNumber() || name == null || name.isBlank()) continue;
            JsonNode probability = firstPresent(value, "prob", "probability");
            result.add(new Candidate(id.longValue(), name.trim(),
                    probability != null && probability.isNumber() ? probability.decimalValue() : null));
            if (result.size() == 5) break;
        }
        return List.copyOf(result);
    }

    private void confirmDishes(Recognition recognition) {
        List<Long> classes = new ArrayList<>();
        List<String> sources = new ArrayList<>();
        List<Object> positions = new ArrayList<>();
        for (FoodItem item : recognition.items()) {
            if (item.candidates() == null || item.candidates().isEmpty())
                throw new GlobalException(ErrorCode.DATA_INVALID, "A recognized dish has no candidate to confirm");
            classes.add(item.candidates().getFirst().classId());
            sources.add("logmeal");
            positions.add(providerPosition(item.position()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("imageId", recognition.imageId());
        body.put("confirmedClass", classes);
        body.put("source", sources);
        body.put("food_item_position", positions);
        postJson("/image/confirm/dish", body);
    }

    private void confirmIngredients(long imageId, List<Ingredient> ingredients) {
        Map<String, List<Map<String, Object>>> perItem = new LinkedHashMap<>();
        for (Ingredient ingredient : ingredients) {
            if (ingredient.amount() == null || ingredient.amount().signum() < 0)
                throw new GlobalException(ErrorCode.DATA_INVALID, "Ingredient amounts must not be negative");
            Map<String, Object> component = new LinkedHashMap<>();
            if (ingredient.providerId() != null) component.put("ingredientId", ingredient.providerId());
            else if (ingredient.barcodeClassId() != null) component.put("barcodeClassId", ingredient.barcodeClassId());
            else component.put("ingredientName", ingredient.name());
            component.put("ingredientAmount", ingredient.amount());
            perItem.computeIfAbsent(ingredient.foodItemPosition(), ignored -> new ArrayList<>()).add(component);
        }
        postJson("/nutrition/confirm/ingredients", Map.of(
                "imageId", imageId,
                "ingredients_per_item", perItem));
    }

    private Object providerPosition(String position) {
        try {
            return Integer.valueOf(position);
        } catch (NumberFormatException ex) {
            return position;
        }
    }

    Result toResult(long imageId, JsonNode recognition, JsonNode ingredients, JsonNode nutrition) {
        Map<String, NutrientValue> nutrients = readNutrients(nutrition);
        if (nutrients.isEmpty())
            throw new GlobalException(ErrorCode.DATA_INVALID, "LogMeal could not determine nutrition for this image");
        return new Result(imageId, readDishName(recognition, ingredients, nutrition),
                readIngredients(ingredients), Map.copyOf(nutrients));
    }

    private Map<String, NutrientValue> readNutrients(JsonNode root) {
        Map<String, NutrientValue> result = new LinkedHashMap<>();
        JsonNode overall = root.path("nutritional_info");
        readNutrientBlock(overall.isMissingNode() ? root : overall, result, false);
        if (result.isEmpty()) readNutrientBlock(root, result, false);
        if (result.isEmpty() && root.path("nutritional_info_per_item").isArray()) {
            for (JsonNode item : root.path("nutritional_info_per_item")) {
                JsonNode block = item.path("nutritional_info");
                readNutrientBlock(block.isMissingNode() ? item : block, result, true);
            }
        }
        return result;
    }

    private void readNutrientBlock(JsonNode block, Map<String, NutrientValue> target, boolean add) {
        if (block == null || !block.isObject()) return;
        JsonNode totals = firstPresent(block, "totalNutrients", "total_nutrients", "nutrients");
        JsonNode container = totals != null ? totals : block;
        if (container.isArray()) {
            for (JsonNode item : container) {
                String rawCode = text(item, "code", "nutrient_code", "nutrientCode");
                putNutrient(target, rawCode, amount(item), text(item, "unit"), add);
            }
        } else if (container.isObject()) {
            for (Map.Entry<String, JsonNode> entry : container.properties()) {
                JsonNode value = entry.getValue();
                BigDecimal amount = value.isNumber() ? value.decimalValue() : amount(value);
                String unit = value.isObject() ? text(value, "unit") : null;
                putNutrient(target, entry.getKey(), amount, unit, add);
            }
        }
        if (!target.containsKey("ENERGY")) {
            JsonNode calories = firstPresent(block, "calories", "energy_kcal");
            if (calories != null && calories.isNumber())
                putNutrient(target, "ENERGY", calories.decimalValue(), "kcal", add);
        }
    }

    private void putNutrient(Map<String, NutrientValue> target, String rawCode, BigDecimal amount,
            String rawUnit, boolean add) {
        if (rawCode == null || amount == null) return;
        String normalized = rawCode.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        String code = NUTRIENT_CODES.getOrDefault(normalized, normalized);
        String unit = normalizeUnit(rawUnit);
        if (unit == null) unit = DEFAULT_UNITS.get(code);
        if (unit == null || code.isBlank()) return;
        NutrientValue current = target.get(code);
        if (add && current != null && current.unit().equals(unit)) amount = current.amount().add(amount);
        else if (add && current != null) return;
        target.put(code, new NutrientValue(unit, amount, DataConfidence.ESTIMATED));
    }

    private List<Ingredient> readIngredients(JsonNode root) {
        List<Ingredient> result = new ArrayList<>();
        JsonNode perItem = root.path("recipe_per_item");
        if (perItem.isArray()) {
            int fallbackPosition = 1;
            for (JsonNode item : perItem) {
                collectIngredients(item.path("recipe"), position(item, Integer.toString(fallbackPosition++)), result);
            }
        }
        if (result.isEmpty()) collectIngredients(root.path("recipe"), "1", result);
        if (result.isEmpty()) collectIngredients(root.path("ingredients"), "1", result);
        return List.copyOf(result);
    }

    private void collectIngredients(JsonNode node, String position, List<Ingredient> target) {
        if (node == null || node.isMissingNode()) return;
        if (node.isObject() && node.path("ingredients").isArray()) node = node.path("ingredients");
        if (!node.isArray()) return;
        int itemIndex = 1;
        for (JsonNode item : node) {
            String name = text(item, "name", "ingredientName", "foodName");
            if (name == null || name.isBlank()) continue;
            JsonNode weight = item.path("weight");
            BigDecimal amount = weight.isNumber() ? weight.decimalValue() : amount(item);
            if (amount == null && weight.isObject()) amount = amount(weight);
            String unit = text(item, "unit");
            if (unit == null && weight.isObject()) unit = text(weight, "unit");
            if (unit == null && weight.isNumber()) unit = "g";
            JsonNode providerId = firstPresent(item, "id", "ingredientId", "ingredient_id");
            JsonNode barcodeClassId = firstPresent(item, "barcode_class_id", "barcodeClassId");
            target.add(new Ingredient(position + ":" + itemIndex++, position,
                    providerId != null && providerId.isNumber() ? providerId.longValue() : null,
                    barcodeClassId != null && barcodeClassId.isNumber() ? barcodeClassId.longValue() : null,
                    name.trim(), amount, normalizeUnit(unit)));
        }
    }

    private String position(JsonNode node, String fallback) {
        JsonNode value = firstPresent(node, "food_item_position", "foodItemPosition", "position");
        if (value == null) return fallback;
        if (value.isNumber()) return Long.toString(value.longValue());
        return value.isString() && !value.asString().isBlank() ? value.asString() : fallback;
    }

    private String readDishName(JsonNode... roots) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (JsonNode root : roots) collectNames(firstPresent(root, "foodName", "foodNames"), names);
        if (names.isEmpty()) collectRecognitionNames(roots[0].path("segmentation_results"), names);
        if (names.isEmpty()) collectRecognitionNames(roots[0].path("recognition_results"), names);
        return names.isEmpty() ? "Món ăn nhận diện từ ảnh" : String.join(" + ", names);
    }

    private void collectRecognitionNames(JsonNode results, Set<String> names) {
        if (!results.isArray()) return;
        for (JsonNode result : results) {
            JsonNode candidates = result.path("recognition_results");
            JsonNode candidate = candidates.isArray() && !candidates.isEmpty() ? candidates.get(0) : result;
            String name = text(candidate, "name", "foodName");
            if (name != null && !name.isBlank()) names.add(name.trim());
        }
    }

    private void collectNames(JsonNode node, Set<String> target) {
        if (node == null) return;
        if (node.isString() && !node.asString().isBlank()) target.add(node.asString().trim());
        else if (node.isArray()) for (JsonNode item : node) collectNames(item, target);
    }

    private BigDecimal amount(JsonNode node) {
        JsonNode value = firstPresent(node, "quantity", "amount", "value", "ingredientAmount", "weight");
        return value != null && value.isNumber() ? value.decimalValue() : null;
    }

    private String text(JsonNode node, String... keys) {
        JsonNode value = firstPresent(node, keys);
        return value != null && value.isString() ? value.asString() : null;
    }

    private JsonNode firstPresent(JsonNode node, String... keys) {
        if (node == null || !node.isObject()) return null;
        for (String key : keys) {
            JsonNode value = node.get(key);
            if (value != null && !value.isNull() && !value.isMissingNode()) return value;
        }
        return null;
    }

    private String normalizeUnit(String unit) {
        if (unit == null || unit.isBlank()) return null;
        return switch (unit.trim().toLowerCase(Locale.ROOT)) {
            case "kcal", "kilocalorie", "kilocalories" -> "kcal";
            case "g", "gram", "grams" -> "g";
            case "mg", "milligram", "milligrams" -> "mg";
            case "ug", "µg", "mcg", "microgram", "micrograms" -> "mcg";
            case "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> "ml";
            default -> unit.trim();
        };
    }

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) throw new GlobalException(ErrorCode.DATA_INVALID, "Image is required");
        String contentType = image.getContentType();
        if (contentType == null || !SUPPORTED_IMAGE_TYPES.contains(contentType.toLowerCase(Locale.ROOT)))
            throw new GlobalException(ErrorCode.DATA_INVALID, "Only JPEG and PNG images are supported");
    }

    private <T> T execute(String operation, ProviderOperation<T> call) {
        try {
            return call.perform();
        } catch (GlobalException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            String body = ex.getResponseBodyAsString().replaceAll("[\\r\\n]+", " ");
            log.warn("LogMeal operation={} failed status={} body={}", operation, ex.getStatusCode(),
                    body.substring(0, Math.min(body.length(), 1000)));
            throw providerFailure(ex.getStatusCode());
        } catch (ResourceAccessException ex) {
            log.warn("LogMeal operation={} transport failure={}", operation, ex.getMessage());
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal is unavailable");
        } catch (IOException ex) {
            throw new GlobalException(ErrorCode.DATA_INVALID, "Could not read the uploaded image");
        } catch (RuntimeException ex) {
            log.warn("LogMeal operation={} returned an invalid response", operation, ex);
            throw new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal returned an invalid response");
        }
    }

    private GlobalException providerFailure(HttpStatusCode status) {
        if (status.value() == 429) return new GlobalException(ErrorCode.TOO_MANY_REQUESTS, "LogMeal rate limit exceeded");
        if (status.is4xxClientError() && status.value() != 401 && status.value() != 403)
            return new GlobalException(ErrorCode.DATA_INVALID, "LogMeal could not analyze the image");
        return new GlobalException(ErrorCode.SERVICE_UNAVAILABLE, "LogMeal is unavailable");
    }

    @FunctionalInterface
    private interface ProviderOperation<T> {
        T perform() throws IOException;
    }
}
