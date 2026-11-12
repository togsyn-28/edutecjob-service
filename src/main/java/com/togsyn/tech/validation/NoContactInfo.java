package com.togsyn.tech.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NoContactInfoValidator.class)
public @interface NoContactInfo {

    String message() default "Please remove phone numbers or email addresses from this field — "
            + "buyers can unlock your verified contact details separately.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
