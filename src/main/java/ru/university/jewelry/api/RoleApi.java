package ru.university.jewelry.api;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ru.university.jewelry.dto.RoleRequest;
import ru.university.jewelry.dto.RoleResponse;

@RequestMapping("/api/roles")
@Tag(name = "Роли")
public interface RoleApi {

    @Operation(summary = "Список ролей с правами")
    @GetMapping
    List<RoleResponse> getAll();

    @Operation(summary = "Роль по id")
    @GetMapping("/{id}")
    RoleResponse get(@PathVariable Long id);

    @Operation(summary = "Создать роль (permissionIds - id прав из /api/permissions)")
    @PostMapping
    RoleResponse create(@RequestBody @Valid RoleRequest request);

    @Operation(summary = "Изменить роль и её набор прав")
    @PutMapping("/{id}")
    RoleResponse update(@PathVariable Long id, @RequestBody @Valid RoleRequest request);

    @Operation(summary = "Удалить роль (если она никому не назначена)")
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id);
}
