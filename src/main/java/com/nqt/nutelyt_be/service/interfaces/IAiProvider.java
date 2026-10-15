package com.nqt.nutelyt_be.service.interfaces;
import com.nqt.nutelyt_be.model.response.AiDraft;
import com.nqt.nutelyt_be.model.response.EatingOutDraftLocalization;
public interface IAiProvider {
    AiDraft generate(String systemPrompt, String contextJson);
    EatingOutDraftLocalization localizeEatingOutDraft(String systemPrompt, String contextJson);
    String model();
}
