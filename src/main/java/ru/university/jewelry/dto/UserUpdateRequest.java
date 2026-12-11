package ru.university.jewelry.dto;

import java.util.Set;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import ru.university.jewelry.validation.ValidPhone;

// изменение пользователя администратором: контакты, блокировка и роли
public record UserUpdateRequest(
        @NotBlank(message = "ФИО не может быть пустым") String fullName,
        @NotBlank(message = "Email не может быть пустым")
        @Email(message = "Некорректный email") String email,
        @ValidPhone String phone,
        Boolean enabled,
        Set<String> roles) {
}
