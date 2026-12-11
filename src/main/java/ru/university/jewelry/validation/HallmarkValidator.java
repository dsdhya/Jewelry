package ru.university.jewelry.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ru.university.jewelry.dto.JewelryRequest;

public class HallmarkValidator implements ConstraintValidator<ValidHallmark, JewelryRequest> {

    @Override
    public boolean isValid(JewelryRequest request, ConstraintValidatorContext context) {
        // пустые значения проверяет @NotNull на самих полях
        if (request == null || request.metal() == null || request.hallmark() == null) {
            return true;
        }
        if (request.metal().isValidHallmark(request.hallmark())) {
            return true;
        }
        // ошибку привязываем к полю hallmark, чтобы в ответе было понятно, что исправлять
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("проба " + request.hallmark()
                        + " недопустима для металла " + request.metal()
                        + ", допустимые: " + request.metal().getAllowedHallmarks())
                .addPropertyNode("hallmark")
                .addConstraintViolation();
        return false;
    }
}
