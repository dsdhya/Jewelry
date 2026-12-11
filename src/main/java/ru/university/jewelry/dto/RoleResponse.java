package ru.university.jewelry.dto;

import java.util.List;

public record RoleResponse(Long id, String title, List<PermissionResponse> permissions) {
}
