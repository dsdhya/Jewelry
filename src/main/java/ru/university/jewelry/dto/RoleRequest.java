package ru.university.jewelry.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RoleRequest(
        @NotBlank(message = "Укажите название роли")
        @Pattern(regexp = "^[a-zA-Z_]+$", message = "Название роли: только латинские буквы и _") String title,
        Set<Long> permissionIds) {
}
