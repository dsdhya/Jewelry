package ru.university.jewelry.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// новое количество позиции; 0 - удалить позицию из корзины
public record CartQuantityRequest(
        @Min(value = 0, message = "Количество не может быть отрицательным")
        @Max(value = 100, message = "Не больше 100 штук одного изделия") int quantity) {
}
