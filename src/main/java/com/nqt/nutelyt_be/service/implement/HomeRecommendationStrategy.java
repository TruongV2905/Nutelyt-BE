package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.service.interfaces.IMealInteractionStrategy;
import org.springframework.stereotype.Component;
import java.util.List;
@Component
public class HomeRecommendationStrategy implements IMealInteractionStrategy {
    public EatingContext supports() { return EatingContext.HOME_RECOMMENDATION; }
    public DataConfidence confidence(DataConfidence source) { return source; }
    public List<String> actions() { return List.of("EAT", "NOT_EAT", "ADJUST_RECIPE", "VIEW_MISSING_INGREDIENTS"); }
}

