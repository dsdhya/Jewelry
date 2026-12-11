package ru.university.jewelry.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.PermissionApi;
import ru.university.jewelry.dto.PermissionRequest;
import ru.university.jewelry.dto.PermissionResponse;
import ru.university.jewelry.service.PermissionService;

@RestController
@RequiredArgsConstructor
public class PermissionController implements PermissionApi {

    private final PermissionService service;

    @Override
    public List<PermissionResponse> getAll() {
        return service.findAll();
    }

    @Override
    public PermissionResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    public PermissionResponse create(PermissionRequest request) {
        return service.create(request);
    }

    @Override
    public PermissionResponse update(Long id, PermissionRequest request) {
        return service.update(id, request);
    }

    @Override
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
