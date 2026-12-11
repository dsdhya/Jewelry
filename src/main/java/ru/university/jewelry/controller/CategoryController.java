package ru.university.jewelry.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
    @PreAuthorize("hasAuthority('CATEGORY:READ')")
    public List<CategoryResponse> getAll() {
        return service.findAll();
    }

    @Override
    @PreAuthorize("hasAuthority('CATEGORY:READ')")
    public CategoryResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    @PreAuthorize("hasAuthority('CATEGORY:WRITE')")
    public CategoryResponse create(CategoryRequest request) {
        return service.create(request);
    }

    @Override
    @PreAuthorize("hasAuthority('CATEGORY:WRITE')")
    public CategoryResponse update(Long id, CategoryRequest request) {
        return service.update(id, request);
    }

    @Override
    @PreAuthorize("hasAuthority('CATEGORY:DELETE')")
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
