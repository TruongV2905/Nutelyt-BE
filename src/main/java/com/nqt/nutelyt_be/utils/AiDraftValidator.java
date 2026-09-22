package com.nqt.nutelyt_be.utils;

import com.nqt.nutelyt_be.model.response.AiDraft;

import java.math.BigDecimal;

/** Structural limits shared by provider parsing and orchestration of any provider implementation. */
public final class AiDraftValidator {
    public static final int MAX_SUMMARY_LENGTH = 3000;
    public static final int MAX_TEXT_LENGTH = 1000;
    public static final int MAX_SUGGESTIONS = 3;
    public static final int MAX_CHANGES = 100;
    public static final int MAX_ID_LENGTH = 36;
    public static final BigDecimal MAX_QUANTITY = new BigDecimal("1000000");

    private AiDraftValidator() {}

    public static boolean isValid(AiDraft draft) {
        return draft != null && draft.summary() != null && !draft.summary().isBlank()
                && draft.summary().length() <= MAX_SUMMARY_LENGTH
                && draft.suggestions() != null && draft.suggestions().size() <= MAX_SUGGESTIONS
                && draft.suggestions().stream().allMatch(s -> s != null && s.length() <= MAX_TEXT_LENGTH)
                && draft.followUp() != null && draft.followUp().length() <= MAX_TEXT_LENGTH
                && draft.changes() != null && draft.changes().size() <= MAX_CHANGES
                && draft.changes().stream().allMatch(c -> c != null && c.ingredientId() != null
                        && !c.ingredientId().isBlank() && c.ingredientId().length() <= MAX_ID_LENGTH
                        && c.quantity() != null && c.quantity().signum() >= 0 && c.quantity().scale() <= 4
                        && c.quantity().compareTo(MAX_QUANTITY) <= 0);
    }
}
