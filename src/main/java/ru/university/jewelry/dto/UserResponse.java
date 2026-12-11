package ru.university.jewelry.dto;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
        Long id,
        String username,
        String fullName,
        String email,
        String phone,
        boolean enabled,
        Set<String> roles,
        Instant createdAt) {
}
