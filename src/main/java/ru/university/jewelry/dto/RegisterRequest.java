package ru.university.jewelry.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ru.university.jewelry.validation.ValidPhone;

public record RegisterRequest(
        @NotBlank(message = "Логин не может быть пустым")
        @Size(min = 3, max = 50, message = "Логин должен быть от 3 до 50 символов") String username,
        @NotBlank(message = "Пароль не может быть пустым")
        @Size(min = 6, max = 100, message = "Пароль должен быть не короче 6 символов") String password,
        @NotBlank(message = "ФИО не может быть пустым") String fullName,
        @NotBlank(message = "Email не может быть пустым")
        @Email(message = "Некорректный email") String email,
        @ValidPhone String phone) {
}
