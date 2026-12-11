package ru.university.jewelry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// право = ресурс + операция, например jewelry + read -> JEWELRY:READ
public record PermissionRequest(
        @NotBlank(message = "Укажите ресурс (например, jewelry)")
        @Pattern(regexp = "^[a-zA-Z_]+$", message = "Ресурс: только латинские буквы и _") String permission,
        @NotBlank(message = "Укажите операцию (например, read)")
        @Pattern(regexp = "^[a-zA-Z_]+$", message = "Операция: только латинские буквы и _") String operation) {
}
