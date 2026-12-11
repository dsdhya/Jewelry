package ru.university.jewelry.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import ru.university.jewelry.validation.ValidPhone;

public record UserRequest(
        @NotBlank(message = "ФИО не может быть пустым") String fullName,
        @NotBlank(message = "Email не может быть пустым")
        @Email(message = "Некорректный email") String email,
        @ValidPhone String phone) {
}
