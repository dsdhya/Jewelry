package ru.university.jewelry.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
    @PreAuthorize("hasAuthority('ROLE:READ')")
    public List<PermissionResponse> getAll() {
        return service.findAll();
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:READ')")
    public PermissionResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:WRITE')")
    public PermissionResponse create(PermissionRequest request) {
        return service.create(request);
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:WRITE')")
    public PermissionResponse update(Long id, PermissionRequest request) {
        return service.update(id, request);
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:DELETE')")
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
