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
import ru.university.jewelry.dto.CategoryRequest;
import ru.university.jewelry.dto.CategoryResponse;

@RequestMapping("/api/categories")
@Tag(name = "Категории")
public interface CategoryApi {

    @Operation(summary = "Список категорий")
    @GetMapping
    List<CategoryResponse> getAll();

    @Operation(summary = "Категория по id")
    @GetMapping("/{id}")
    CategoryResponse get(@PathVariable Long id);

    @Operation(summary = "Создать категорию")
    @PostMapping
    CategoryResponse create(@RequestBody @Valid CategoryRequest request);

    @Operation(summary = "Изменить категорию")
    @PutMapping("/{id}")
    CategoryResponse update(@PathVariable Long id, @RequestBody @Valid CategoryRequest request);

    @Operation(summary = "Удалить категорию (только пустую)")
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id);
}
