package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.service.interfaces.IMealInteractionStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.List;
@Component @RequiredArgsConstructor
public class MealInteractionStrategyFactory {
    private final List<IMealInteractionStrategy> strategies;
    public IMealInteractionStrategy get(EatingContext context) {
        return strategies.stream().filter(s -> s.supports() == context).findFirst()
                .orElseThrow(() -> new GlobalException(ErrorCode.DATA_INVALID, "eating context is required"));
    }
}

