package com.nqt.nutelyt_be.service.implement;
import com.nqt.nutelyt_be.constant.*;
import com.nqt.nutelyt_be.service.interfaces.IMealInteractionStrategy;
import org.springframework.stereotype.Component;
import java.util.List;
@Component
public class EatingOutStrategy implements IMealInteractionStrategy {
    public EatingContext supports() { return EatingContext.EATING_OUT; }
    public DataConfidence confidence(DataConfidence source) { return source == DataConfidence.UNKNOWN ? source : DataConfidence.ESTIMATED; }
    public List<String> actions() { return List.of("EAT", "NOT_EAT", "EATING_OUT_GUIDANCE"); }
}

