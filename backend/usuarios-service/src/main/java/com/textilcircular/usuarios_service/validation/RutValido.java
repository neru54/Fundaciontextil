package com.textilcircular.usuarios_service.validation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** RUT chileno con dígito verificador correcto (módulo 11). */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = RutValidator.class)
public @interface RutValido {

    String message() default "El RUT no es válido (ej: 12.345.678-5)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
