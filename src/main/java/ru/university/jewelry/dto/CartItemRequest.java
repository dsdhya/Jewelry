package ru.university.jewelry.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CartItemRequest(
        @NotNull(message = "Укажите изделие") Long jewelryId,
        @Min(value = 1, message = "Количество должно быть не меньше 1")
        @Max(value = 100, message = "Не больше 100 штук одного изделия") int quantity) {
}
