package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.constant.*;
import java.util.List;
public interface IMealInteractionStrategy {
    EatingContext supports();
    DataConfidence confidence(DataConfidence source);
    List<String> actions();
}

