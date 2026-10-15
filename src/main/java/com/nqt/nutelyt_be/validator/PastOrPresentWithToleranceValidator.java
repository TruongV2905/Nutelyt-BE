package com.nqt.nutelyt_be.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Instant;

public class PastOrPresentWithToleranceValidator
        implements ConstraintValidator<PastOrPresentWithTolerance, Instant> {
    private long toleranceSeconds;

    @Override
    public void initialize(PastOrPresentWithTolerance annotation) {
        toleranceSeconds = annotation.toleranceSeconds();
    }

    @Override
    public boolean isValid(Instant value, ConstraintValidatorContext context) {
        if (value == null) return true;
        Instant latestAccepted = context.getClockProvider().getClock().instant().plusSeconds(toleranceSeconds);
        return !value.isAfter(latestAccepted);
    }
}
