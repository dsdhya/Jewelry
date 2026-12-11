package ru.university.jewelry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelOrderRequest(
        @NotBlank(message = "Укажите причину отмены")
        @Size(max = 500, message = "Причина отмены не длиннее 500 символов") String reason) {
}
