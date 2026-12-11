package ru.university.jewelry.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// кастомная валидация: проба должна быть допустимой для выбранного металла
// (например, для серебра 925 - можно, 585 - нельзя). Ставится на класс запроса,
// потому что проверка зависит сразу от двух полей: metal и hallmark
@Documented
@Constraint(validatedBy = HallmarkValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidHallmark {

    String message() default "Проба недопустима для выбранного металла";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
