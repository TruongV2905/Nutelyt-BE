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
import com.nqt.nutelyt_be.service.interfaces.IMealLog;
import com.nqt.nutelyt_be.utils.NutritionSnapshotCodec;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service @RequiredArgsConstructor
public class MealLogService implements IMealLog {
    private final MealLogRepository logs;
    private final FoodAnalysisRepository analyses;
    private final UserRepository users;
    private final NutritionSnapshotCodec codec;
    private final MealLogMapper mapper;
    private final AiNutritionProperties properties;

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
    public DashboardResponse dashboard(UUID userId) {
        ZoneId zone = ZoneId.of(properties.getTimezone());
        LocalDate to = LocalDate.now(zone);
        LocalDate from = to.minusDays(6);
        List<MealLog> meals = logs.findAllByUserIdAndConsumedAtGreaterThanEqualAndConsumedAtLessThanOrderByConsumedAtAsc(
                userId, from.atStartOfDay(zone).toInstant(), to.plusDays(1).atStartOfDay(zone).toInstant());
        List<DashboardResponse.Day> days = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            LocalDate date = day;
            List<MealLog> dayMeals = meals.stream().filter(m -> m.getConsumedAt().atZone(zone).toLocalDate().equals(date)).toList();
            days.add(new DashboardResponse.Day(day, dayMeals.size(), aggregate(dayMeals)));
        }
        return new DashboardResponse(from, to, zone.getId(), meals.size(), aggregate(meals), days);
    }

    private Map<String, NutrientValue> aggregate(List<MealLog> meals) {
        Map<String, String> units = new TreeMap<>(Map.of("ENERGY", "kcal", "PROTEIN", "g", "CARBOHYDRATE", "g",
                "FAT", "g", "SUGAR", "g", "SODIUM", "mg", "FIBER", "g"));
        List<Map<String, NutrientValue>> snapshots = meals.stream()
                .map(m -> codec.read(m.getNutritionSnapshot(), NutritionSnapshot.class).nutrients()).toList();
        snapshots.forEach(s -> s.forEach((code, value) -> units.putIfAbsent(code, value.unit())));
        Map<String, NutrientValue> result = new TreeMap<>();
        units.forEach((code, unit) -> {
            BigDecimal total = BigDecimal.ZERO;
            DataConfidence confidence = DataConfidence.KNOWN;
            for (var snapshot : snapshots) {
                var value = snapshot.get(code);
                if (value == null || value.amount() == null || !Objects.equals(unit, value.unit())) {
                    total = null; confidence = DataConfidence.UNKNOWN; break;
                }
                total = total.add(value.amount());
                if (value.confidence() == DataConfidence.ESTIMATED) confidence = DataConfidence.ESTIMATED;
            }
            result.put(code, new NutrientValue(unit, total, confidence));
        });
        return result;
    }

    private MealLogResponse response(MealLog entity) {
        return mapper.toResponse(entity, codec.read(entity.getNutritionSnapshot(), NutritionSnapshot.class).nutrients());
    }
    public record NutritionSnapshot(Map<String, NutrientValue> nutrients) {}
}

