package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.response.AiDraft;
public interface IAiProvider {
    AiDraft generate(String systemPrompt, String contextJson);
    String model();
}

