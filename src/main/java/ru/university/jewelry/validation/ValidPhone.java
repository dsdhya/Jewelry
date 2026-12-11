package ru.university.jewelry.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// кастомная валидация российского номера телефона: +7XXXXXXXXXX или 8XXXXXXXXXX.
// Пробелы, дефисы и скобки допускаются. Пустое значение разрешено (поле необязательное)
@Documented
@Constraint(validatedBy = PhoneValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPhone {

    String message() default "Телефон должен быть в формате +7XXXXXXXXXX или 8XXXXXXXXXX";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
