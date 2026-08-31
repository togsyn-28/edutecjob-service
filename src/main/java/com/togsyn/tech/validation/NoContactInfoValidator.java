package com.togsyn.tech.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class NoContactInfoValidator implements ConstraintValidator<NoContactInfo, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return !ContactInfoDetector.containsContactInfo(value);
    }
}
