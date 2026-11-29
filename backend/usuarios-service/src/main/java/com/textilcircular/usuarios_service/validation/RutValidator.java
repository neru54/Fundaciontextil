package com.textilcircular.usuarios_service.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class RutValidator implements ConstraintValidator<RutValido, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // El vacío lo reporta @NotBlank
        if (value == null || value.isBlank()) {
            return true;
        }
        return RutUtils.esValido(value);
    }
}
