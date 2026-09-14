package com.nqt.nutelyt_be.validator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Target({
        ElementType.FIELD,
        ElementType.PARAMETER
})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(
        validatedBy = EnumValidatorClass.class
)
public @interface EnumValidator {

    Class<? extends Enum<?>> enumClass();

    String message() default "INVALID_ENUM";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
