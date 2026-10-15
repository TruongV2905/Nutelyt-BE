package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.config.AiNutritionProperties;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.entity.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.mapper.MealLogMapper;
import com.nqt.nutelyt_be.model.request.HistoryRequest;
import com.nqt.nutelyt_be.model.request.MealLogRequest;
import com.nqt.nutelyt_be.model.request.AnalysisDecisionRequest;
import com.nqt.nutelyt_be.model.response.*;
import com.nqt.nutelyt_be.repository.*;
import com.nqt.nutelyt_be.service.interfaces.IAiProvider;
import com.nqt.nutelyt_be.service.interfaces.IMealLog;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.text.Normalizer;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service @RequiredArgsConstructor
public class MealLogService implements IMealLog {
    private static final int MAX_INSIGHT_CACHE_ENTRIES = 1_000;
    private final MealLogRepository logs;
    private final FoodAnalysisRepository analyses;
    private final UserRepository users;
    private final NutritionSnapshotCodec codec;
    private final MealLogMapper mapper;
    private final AiNutritionProperties properties;
    private final HealthProfileRepository healthProfiles;
    private final IAiProvider aiProvider;
    private final Map<InsightCacheKey, WeeklyInsightResponse> insightCache = Collections.synchronizedMap(
            new LinkedHashMap<>(128, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<InsightCacheKey, WeeklyInsightResponse> eldest) {
                    return size() > MAX_INSIGHT_CACHE_ENTRIES;
                }
            });

    @Override @Transactional
    public MealLogResponse eat(UUID userId, MealLogRequest request) {
        // Serializes request keys across analyses for this user, before reading or inserting the key.
        User user = users.findByIdForUpdate(userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        Instant consumed = request.consumedAt().truncatedTo(ChronoUnit.MICROS);
        var existing = logs.findByUserIdAndClientRequestId(userId, request.clientRequestId());
        if (existing.isPresent()) {
            MealLog log = existing.get();
            if (!log.getAnalysis().getId().equals(request.analysisId())
                    || log.getServingAmount().compareTo(request.servingAmount()) != 0
                    || log.getMealType() != request.mealType() || !log.getConsumedAt().equals(consumed))
                throw new GlobalException(ErrorCode.CONFLICT, "clientRequestId was used for a different meal");
            return response(log);
        }
        FoodAnalysis analysis = analyses.lockOwned(request.analysisId(), userId)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        FoodAnalysisResponse snapshot = codec.read(analysis.getResultSnapshot(), FoodAnalysisResponse.class);
        var values = new TreeMap<String, NutrientValue>();
        snapshot.nutrition().forEach((code, value) -> values.put(code, new NutrientValue(value.unit(),
                value.amount() == null ? null : value.amount().multiply(request.servingAmount())
                        .divide(snapshot.servingAmount(), 4, RoundingMode.HALF_UP), value.confidence())));
        MealLog log = MealLog.builder().user(user).analysis(analysis).clientRequestId(request.clientRequestId())
                .servingAmount(request.servingAmount()).mealType(request.mealType()).consumedAt(consumed)
                .nutritionSnapshot(codec.write(new NutritionSnapshot(values))).build();
        analysis.setDecision(MealDecision.EAT);
        return response(logs.saveAndFlush(log));
    }

    @Override @Transactional
    public void decide(UUID userId, UUID analysisId, AnalysisDecisionRequest request) {
        if (request.decision() != MealDecision.NOT_EAT)
            throw new GlobalException(ErrorCode.DATA_INVALID, "confirm EAT through POST /api/meal-logs with a request key");
        users.findByIdForUpdate(userId).orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        FoodAnalysis analysis = analyses.lockOwned(analysisId, userId)
                .orElseThrow(() -> new GlobalException(ErrorCode.NOT_FOUND));
        if (logs.existsByAnalysisId(analysisId)) throw new GlobalException(ErrorCode.CONFLICT, "a confirmed meal already exists");
        analysis.setDecision(MealDecision.NOT_EAT);
    }

    @Override @Transactional(readOnly = true)
    public PageResponse<MealLogResponse> history(UUID userId, HistoryRequest request) {
        return PageResponse.fromPage(logs.findAllByUserId(userId, PageRequest.of(request.getPage(), request.getSize(),
                Sort.by("consumedAt").descending().and(Sort.by("id")))).map(this::response));
    }

    @Override @Transactional(readOnly = true)
    public DashboardResponse dashboard(UUID userId, int trackedDays) {
        ZoneId zone = ZoneId.of(properties.getTimezone());
        LocalDate today = LocalDate.now(zone);
        LocalDate from;
        LocalDate to;
        if (trackedDays == 7) {
            from = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            to = from.plusDays(6);
        } else {
            to = today;
            from = to.minusDays(trackedDays - 1L);
        }
        List<MealLog> meals = logs.findAllByUserIdAndConsumedAtGreaterThanEqualAndConsumedAtLessThanOrderByConsumedAtAsc(
                userId, from.atStartOfDay(zone).toInstant(), to.plusDays(1).atStartOfDay(zone).toInstant());
        Map<String, DashboardResponse.NutrientTarget> targets = targets(userId);
        List<DashboardResponse.Day> days = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            LocalDate date = day;
            List<MealLog> dayMeals = meals.stream().filter(m -> m.getConsumedAt().atZone(zone).toLocalDate().equals(date)).toList();
            Map<String, NutrientValue> dayTotals = aggregate(dayMeals);
            days.add(new DashboardResponse.Day(day, dayMeals.size(), dayTotals,
                    targetAchieved(dayMeals, dayTotals, targets)));
        }
        Map<String, NutrientValue> totals = aggregate(meals);
        DashboardResponse.TargetAdherence adherence = targetAdherence(days, trackedDays);
        return new DashboardResponse(from, to, zone.getId(), meals.size(), trackedDays,
                days.stream().filter(day -> day.mealCount() > 0).count(), totals, averages(days), targets,
                adherence, days,
                warnings(meals, zone), foodGroups(meals), recentMeals(meals));
    }

    @Override @Transactional(readOnly = true)
    public WeeklyInsightResponse weeklyInsight(UUID userId, int days) {
        DashboardResponse dashboard = dashboard(userId, days);
        InsightCacheKey cacheKey = new InsightCacheKey(userId, dashboard.from(), dashboard.to(), dashboard.hashCode());
        WeeklyInsightResponse cached = insightCache.get(cacheKey);
        if (cached != null) return cached;
        Instant generatedAt = Instant.now();
        try {
            Map<String, Object> facts = new LinkedHashMap<>();
            facts.put("from", dashboard.from());
            facts.put("to", dashboard.to());
            facts.put("averages", dashboard.averages());
            facts.put("targets", dashboard.targets());
            facts.put("targetAdherence", dashboard.targetAdherence());
            facts.put("warnings", dashboard.warnings());
            facts.put("foodGroups", dashboard.foodGroups());
            AiDraft draft = aiProvider.generate("""
                    Bạn là trợ lý dinh dưỡng. Chỉ diễn giải các facts JSON đã được backend tính.
                    Không tự tạo số liệu, ngưỡng, chẩn đoán hay cảnh báo mới. Viết tiếng Việt ngắn gọn,
                    thân thiện cho thẻ nhận xét tuần. changes phải là mảng rỗng, followUp để trống.
                    """, codec.write(facts));
            WeeklyInsightResponse result = new WeeklyInsightResponse(AiStatus.AVAILABLE, draft.summary(), draft.suggestions(),
                    "weekly-dashboard-v1", generatedAt);
            insightCache.put(cacheKey, result);
            return result;
        } catch (RuntimeException unavailable) {
            return new WeeklyInsightResponse(AiStatus.UNAVAILABLE, null, List.of(),
                    "weekly-dashboard-v1", generatedAt);
        }
    }

    static Map<String, NutrientValue> averages(List<DashboardResponse.Day> days) {
        Set<String> codes = new TreeSet<>(NutrientCodes.coreUnits().keySet());
        days.forEach(day -> codes.addAll(day.totals().keySet()));
        Map<String, NutrientValue> result = new TreeMap<>();
        boolean hasMeals = days.stream().anyMatch(day -> day.mealCount() > 0);
        for (String code : codes) {
            String unit = NutrientCodes.coreUnits().get(code);
            BigDecimal total = BigDecimal.ZERO;
            boolean hasKnownMealDay = false;
            boolean incomplete = false;
            DataConfidence confidence = DataConfidence.KNOWN;
            for (DashboardResponse.Day day : days) {
                NutrientValue value = day.totals().get(code);
                if (unit == null && value != null) unit = value.unit();
                if (day.mealCount() == 0) continue;
                if (value == null || value.amount() == null || !Objects.equals(unit, value.unit())) {
                    incomplete = true;
                    continue;
                }
                hasKnownMealDay = true;
                total = total.add(value.amount());
                if (value.confidence() == DataConfidence.ESTIMATED) confidence = DataConfidence.ESTIMATED;
            }
            if (!hasMeals) {
                result.put(code, new NutrientValue(unit, BigDecimal.ZERO.setScale(4), DataConfidence.KNOWN));
            } else if (!hasKnownMealDay) {
                result.put(code, new NutrientValue(unit, null, DataConfidence.UNKNOWN));
            } else {
                if (incomplete) confidence = DataConfidence.ESTIMATED;
                result.put(code, new NutrientValue(unit,
                        total.divide(BigDecimal.valueOf(days.size()), 4, RoundingMode.HALF_UP), confidence));
            }
        }
        return result;
    }

    private Map<String, DashboardResponse.NutrientTarget> targets(UUID userId) {
        return healthProfiles.findByUserId(userId).filter(profile -> profile.getBmr() != null).map(profile -> {
            double multiplier = switch (profile.getActivityLevel() == null ? ActivityLevel.SEDENTARY : profile.getActivityLevel()) {
                case SEDENTARY -> 1.2; case LIGHT -> 1.375; case MODERATE -> 1.55;
                case ACTIVE -> 1.725; case VERY_ACTIVE -> 1.9;
            };
            double adjustment = 0;
            String goal = profile.getHealthGoal() == null ? "" : profile.getHealthGoal().getCode().toUpperCase(Locale.ROOT);
            if (goal.contains("LOSS") || goal.contains("LOSE")) adjustment = -500;
            else if (goal.contains("GAIN")) adjustment = 300;
            BigDecimal energy = BigDecimal.valueOf(Math.max(1200, profile.getBmr() * multiplier + adjustment))
                    .setScale(0, RoundingMode.HALF_UP);
            Map<String, DashboardResponse.NutrientTarget> result = new LinkedHashMap<>();
            result.put("ENERGY", target("kcal", energy, new BigDecimal("0.95"), new BigDecimal("1.05")));
            result.put("CARBOHYDRATE", target("g", energy.multiply(new BigDecimal("0.50"))
                    .divide(BigDecimal.valueOf(4), 0, RoundingMode.HALF_UP), new BigDecimal("0.90"), new BigDecimal("1.10")));
            result.put("PROTEIN", target("g", energy.multiply(new BigDecimal("0.20"))
                    .divide(BigDecimal.valueOf(4), 0, RoundingMode.HALF_UP), new BigDecimal("0.90"), new BigDecimal("1.10")));
            result.put("FAT", target("g", energy.multiply(new BigDecimal("0.30"))
                    .divide(BigDecimal.valueOf(9), 0, RoundingMode.HALF_UP), new BigDecimal("0.90"), new BigDecimal("1.10")));
            return Collections.unmodifiableMap(result);
        }).orElseGet(Map::of);
    }

    private DashboardResponse.NutrientTarget target(String unit, BigDecimal value, BigDecimal min, BigDecimal max) {
        return new DashboardResponse.NutrientTarget(unit, value.multiply(min).setScale(0, RoundingMode.HALF_UP),
                value.multiply(max).setScale(0, RoundingMode.HALF_UP), value);
    }

    private boolean targetAchieved(List<MealLog> meals, Map<String, NutrientValue> totals,
            Map<String, DashboardResponse.NutrientTarget> targets) {
        if (meals.isEmpty() || !withinNutritionTargets(totals, targets)) return false;
        return meals.stream().map(this::analysisSnapshot).map(FoodAnalysisResponse::assessment)
                .filter(Objects::nonNull).noneMatch(assessment -> assessment.hardConflict()
                        || safeObservations(assessment).stream().anyMatch(o -> "HIGH".equalsIgnoreCase(o.severity())));
    }

    static boolean withinNutritionTargets(Map<String, NutrientValue> totals,
            Map<String, DashboardResponse.NutrientTarget> targets) {
        for (String code : List.of("ENERGY", "CARBOHYDRATE", "PROTEIN", "FAT")) {
            NutrientValue value = totals.get(code);
            DashboardResponse.NutrientTarget target = targets.get(code);
            if (value == null || value.amount() == null || target == null
                    || !Objects.equals(value.unit(), target.unit())
                    || value.amount().compareTo(target.min()) < 0
                    || value.amount().compareTo(target.max()) > 0) return false;
        }
        return true;
    }

    static DashboardResponse.TargetAdherence targetAdherence(List<DashboardResponse.Day> days, int trackedDays) {
        int achieved = (int) days.stream().filter(DashboardResponse.Day::targetAchieved).count();
        int percentage = trackedDays == 0 ? 0 : (int) Math.round(achieved * 100.0 / trackedDays);
        return new DashboardResponse.TargetAdherence(achieved, trackedDays, percentage);
    }

    private List<DashboardResponse.Warning> warnings(List<MealLog> meals, ZoneId zone) {
        Map<String, WarningAccumulator> grouped = new HashMap<>();
        for (MealLog meal : meals) {
            FoodAnalysisResponse analysis = analysisSnapshot(meal);
            if (analysis.assessment() == null) continue;
            LocalDate date = meal.getConsumedAt().atZone(zone).toLocalDate();
            for (AssessmentResponse.Observation observation : safeObservations(analysis.assessment())) {
                if (observation.scoreDelta() >= 0 && !List.of("HIGH", "MEDIUM").contains(observation.severity())) continue;
                grouped.computeIfAbsent(observation.code(), ignored -> new WarningAccumulator(observation)).dates.add(date);
            }
        }
        return grouped.values().stream().sorted(Comparator
                        .comparingInt((WarningAccumulator warning) -> severityRank(warning.observation.severity())).reversed()
                        .thenComparing(Comparator.comparingInt((WarningAccumulator warning) -> warning.dates.size()).reversed()))
                .map(warning -> new DashboardResponse.Warning(warning.observation.code(), warning.observation.severity(),
                        warningTitle(warning.observation.code()), warning.observation.message(),
                        nutrientCode(warning.observation.code()), warning.observation.actual(),
                        warning.observation.referenceValue(), warning.observation.unit(), warning.dates.size())).toList();
    }

    private List<DashboardResponse.FoodGroup> foodGroups(List<MealLog> meals) {
        Map<String, Long> counts = new HashMap<>();
        for (MealLog meal : meals) {
            FoodAnalysisResponse analysis = analysisSnapshot(meal);
            Set<String> mealGroups = new HashSet<>();
            if (analysis.recipe() != null && analysis.recipe().getIngredients() != null) {
                analysis.recipe().getIngredients().forEach(ingredient -> mealGroups.add(classify(ingredient.getFood() == null
                        ? ingredient.getRawText() : ingredient.getFood().getName())));
            }
            if (mealGroups.isEmpty()) mealGroups.add(classify(analysis.recipe() == null ? null : analysis.recipe().getName()));
            mealGroups.forEach(group -> counts.merge(group, 1L, Long::sum));
        }
        return counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey())).limit(6)
                .map(entry -> new DashboardResponse.FoodGroup(entry.getKey(), foodGroupLabel(entry.getKey()), entry.getValue())).toList();
    }

    private List<DashboardResponse.RecentMeal> recentMeals(List<MealLog> meals) {
        return meals.stream().sorted(Comparator.comparing(MealLog::getConsumedAt).reversed()
                        .thenComparing(MealLog::getId, Comparator.reverseOrder())).limit(5).map(meal -> {
                    FoodAnalysisResponse analysis = analysisSnapshot(meal);
                    AssessmentResponse assessment = analysis.assessment();
                    List<AssessmentResponse.Observation> observations = assessment == null ? List.of() : safeObservations(assessment);
                    List<DashboardResponse.Tag> tags = observations.stream().limit(3)
                            .map(o -> new DashboardResponse.Tag(o.code(), warningTitle(o.code()), o.severity())).toList();
                    String suggestion = analysis.ai() == null || analysis.ai().suggestions().isEmpty()
                            ? null : analysis.ai().suggestions().getFirst();
                    return new DashboardResponse.RecentMeal(meal.getId(), analysis.id(), meal.getConsumedAt(), meal.getMealType(),
                            analysis.recipe() == null ? "Món ăn" : analysis.recipe().getName(), imageUrl(analysis),
                            assessment == null ? null : assessment.level(), assessment == null ? null : assessment.score(), tags, suggestion);
                }).toList();
    }

    private FoodAnalysisResponse analysisSnapshot(MealLog meal) {
        return codec.read(meal.getAnalysis().getResultSnapshot(), FoodAnalysisResponse.class);
    }

    private List<AssessmentResponse.Observation> safeObservations(AssessmentResponse assessment) {
        return assessment.observations() == null ? List.of() : assessment.observations();
    }

    private String imageUrl(FoodAnalysisResponse analysis) {
        return analysis.recipe() != null && analysis.recipe().getFood() != null ? analysis.recipe().getFood().getImageUrl() : null;
    }

    private String classify(String value) {
        String text = normalize(value);
        if (contains(text, "rice", "com", "bread", "banh", "noodle", "bun", "pho", "potato", "khoai")) return "STARCH";
        if (contains(text, "pork", "beef", "heo", "bo ", "thit bo")) return "RED_MEAT";
        if (contains(text, "chicken", "duck", "ga ", "vit")) return "POULTRY";
        if (contains(text, "fish", "shrimp", "salmon", "ca ", "tom", "hai san")) return "SEAFOOD";
        if (contains(text, "vegetable", "salad", "rau", "bean", "dau")) return "VEGETABLE";
        if (contains(text, "fruit", "apple", "banana", "trai cay", "tao", "chuoi")) return "FRUIT";
        if (contains(text, "milk", "cheese", "yogurt", "sua", "pho mai")) return "DAIRY";
        if (contains(text, "fried", "deep fry", "chien", "ran")) return "FRIED_FOOD";
        if (contains(text, "soda", "soft drink", "tra sua", "nuoc ngot")) return "SWEETENED_DRINK";
        return "OTHER";
    }

    private String normalize(String value) {
        return Normalizer.normalize(Objects.toString(value, ""), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private boolean contains(String value, String... tokens) {
        return Arrays.stream(tokens).anyMatch(value::contains);
    }

    private String foodGroupLabel(String code) {
        return switch (code) {
            case "STARCH" -> "Tinh bột"; case "RED_MEAT" -> "Thịt đỏ"; case "POULTRY" -> "Gia cầm";
            case "SEAFOOD" -> "Hải sản"; case "VEGETABLE" -> "Rau xanh"; case "FRUIT" -> "Trái cây";
            case "DAIRY" -> "Sữa"; case "FRIED_FOOD" -> "Đồ chiên";
            case "SWEETENED_DRINK" -> "Đồ uống ngọt"; default -> "Khác";
        };
    }

    private String warningTitle(String code) {
        String known = switch (code) {
            case "SODIUM_HIGH" -> "Natri hơi cao";
            case "FIBER_LOW" -> "Chất xơ thấp";
            case "SUGAR_HIGH", "ADDED_SUGAR_HIGH" -> "Đường hơi cao";
            case "FAT_HIGH" -> "Chất béo hơi cao";
            case "ENERGY_HIGH" -> "Năng lượng hơi cao";
            case "PROTEIN_LOW" -> "Chất đạm thấp";
            default -> null;
        };
        if (known != null) return known;
        String text = code.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private String nutrientCode(String warningCode) {
        return NutrientCodes.coreUnits().keySet().stream().filter(warningCode::contains).findFirst().orElse(null);
    }

    private int severityRank(String severity) {
        return switch (Objects.toString(severity, "")) { case "HIGH" -> 4; case "MEDIUM" -> 3; case "LOW" -> 2; default -> 1; };
    }

    private static class WarningAccumulator {
        private final AssessmentResponse.Observation observation;
        private final Set<LocalDate> dates = new HashSet<>();
        private WarningAccumulator(AssessmentResponse.Observation observation) { this.observation = observation; }
    }

    private record InsightCacheKey(UUID userId, LocalDate from, LocalDate to, int dataVersion) {}

    private Map<String, NutrientValue> aggregate(List<MealLog> meals) {
        List<Map<String, NutrientValue>> snapshots = meals.stream()
                .map(m -> codec.read(m.getNutritionSnapshot(), NutritionSnapshot.class).nutrients()).toList();
        return aggregateSnapshots(snapshots);
    }

    static Map<String, NutrientValue> aggregateSnapshots(List<Map<String, NutrientValue>> snapshots) {
        Map<String, String> units = new TreeMap<>(NutrientCodes.coreUnits());
        snapshots.forEach(s -> s.forEach((code, value) -> units.putIfAbsent(code, value.unit())));
        Map<String, NutrientValue> result = new TreeMap<>();
        units.forEach((code, unit) -> {
            BigDecimal total = BigDecimal.ZERO;
            DataConfidence confidence = DataConfidence.KNOWN;
            boolean hasValue = false;
            boolean incomplete = false;
            for (var snapshot : snapshots) {
                var value = snapshot.get(code);
                if (value == null || value.amount() == null || !Objects.equals(unit, value.unit())) {
                    incomplete = true;
                    continue;
                }
                hasValue = true;
                total = total.add(value.amount());
                if (value.confidence() != DataConfidence.KNOWN) confidence = DataConfidence.ESTIMATED;
            }
            if (!snapshots.isEmpty() && !hasValue) {
                result.put(code, new NutrientValue(unit, null, DataConfidence.UNKNOWN));
            } else {
                if (incomplete) confidence = DataConfidence.ESTIMATED;
                result.put(code, new NutrientValue(unit, total, confidence));
            }
        });
        return result;
    }

    private MealLogResponse response(MealLog entity) {
        return mapper.toResponse(entity, codec.read(entity.getNutritionSnapshot(), NutritionSnapshot.class).nutrients());
    }
    public record NutritionSnapshot(Map<String, NutrientValue> nutrients) {}
}
