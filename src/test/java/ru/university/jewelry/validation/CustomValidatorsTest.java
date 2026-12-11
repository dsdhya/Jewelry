package ru.university.jewelry.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.UserRequest;
import ru.university.jewelry.model.MetalType;

// проверка кастомных аннотаций @ValidHallmark и @ValidPhone без Spring
class CustomValidatorsTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private JewelryRequest jewelry(MetalType metal, int hallmark) {
        return new JewelryRequest("R-1", "Кольцо", 1L, metal, hallmark,
                new BigDecimal("2.00"), null, null, new BigDecimal("1000.00"), 1);
    }

    @Test
    @DisplayName("@ValidHallmark: серебро 925 - допустимо")
    void validHallmark_Passes() {
        assertThat(validator.validate(jewelry(MetalType.SILVER, 925))).isEmpty();
    }

    @Test
    @DisplayName("@ValidHallmark: серебро 585 - ошибка на поле hallmark")
    void invalidHallmark_Fails() {
        Set<ConstraintViolation<JewelryRequest>> violations = validator.validate(jewelry(MetalType.SILVER, 585));

        assertThat(violations).hasSize(1);
        ConstraintViolation<JewelryRequest> violation = violations.iterator().next();
        assertThat(violation.getPropertyPath().toString()).isEqualTo("hallmark");
        assertThat(violation.getMessage()).contains("585").contains("SILVER");
    }

    @Test
    @DisplayName("@ValidPhone: корректные форматы и пустое значение")
    void validPhones_Pass() {
        for (String phone : new String[] { "+79991234567", "89991234567", "+7 (999) 123-45-67", null, "" }) {
            assertThat(validator.validate(new UserRequest("Иван", "ivan@example.com", phone)))
                    .as("телефон %s", phone).isEmpty();
        }
    }

    @Test
    @DisplayName("@ValidPhone: некорректные номера")
    void invalidPhones_Fail() {
        for (String phone : new String[] { "12345", "+1 999 123 45 67", "+7999123456", "телефон" }) {
            assertThat(validator.validate(new UserRequest("Иван", "ivan@example.com", phone)))
                    .as("телефон %s", phone).hasSize(1);
        }
    }
}
