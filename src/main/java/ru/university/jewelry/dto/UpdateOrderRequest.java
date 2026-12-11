package ru.university.jewelry.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateOrderRequest(
        @NotBlank(message = "Укажите адрес доставки") String deliveryAddress) {
}
