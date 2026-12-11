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
import ru.university.jewelry.dto.PermissionRequest;
import ru.university.jewelry.dto.PermissionResponse;

@RequestMapping("/api/permissions")
@Tag(name = "Права доступа")
public interface PermissionApi {

    @Operation(summary = "Список прав")
    @GetMapping
    List<PermissionResponse> getAll();

    @Operation(summary = "Право по id")
    @GetMapping("/{id}")
    PermissionResponse get(@PathVariable Long id);

    @Operation(summary = "Создать право (ресурс + операция)")
    @PostMapping
    PermissionResponse create(@RequestBody @Valid PermissionRequest request);

    @Operation(summary = "Изменить право")
    @PutMapping("/{id}")
    PermissionResponse update(@PathVariable Long id, @RequestBody @Valid PermissionRequest request);

    @Operation(summary = "Удалить право (если оно не назначено ролям)")
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id);
}
