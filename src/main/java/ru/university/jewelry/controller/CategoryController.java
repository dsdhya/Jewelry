package ru.university.jewelry.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.CategoryApi;
import ru.university.jewelry.dto.CategoryRequest;
import ru.university.jewelry.dto.CategoryResponse;
import ru.university.jewelry.service.CategoryService;

@RestController
@RequiredArgsConstructor
public class CategoryController implements CategoryApi {

    private final CategoryService service;

    @Override
    public List<CategoryResponse> getAll() {
        return service.findAll();
    }

    @Override
    public CategoryResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    public CategoryResponse create(CategoryRequest request) {
        return service.create(request);
    }

    @Override
    public CategoryResponse update(Long id, CategoryRequest request) {
        return service.update(id, request);
    }

    @Override
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
