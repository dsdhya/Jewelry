package ru.university.jewelry.validation;

import java.util.regex.Pattern;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PhoneValidator implements ConstraintValidator<ValidPhone, String> {

    private static final Pattern RU_PHONE = Pattern.compile("^(\\+7|8)\\d{10}$");

    @Override
    public boolean isValid(String phone, ConstraintValidatorContext context) {
        if (phone == null || phone.isBlank()) {
            return true;
        }
        String normalized = phone.replaceAll("[\\s()\\-]", "");
        return RU_PHONE.matcher(normalized).matches();
    }
}
