package ru.university.jewelry.dto;

import jakarta.validation.constraints.NotBlank;

public record CheckoutRequest(
        @NotBlank(message = "Укажите адрес доставки") String deliveryAddress) {
}
