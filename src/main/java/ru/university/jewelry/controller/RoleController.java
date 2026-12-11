package ru.university.jewelry.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.RoleApi;
import ru.university.jewelry.dto.RoleRequest;
import ru.university.jewelry.dto.RoleResponse;
import ru.university.jewelry.service.RoleService;

@RestController
@RequiredArgsConstructor
public class RoleController implements RoleApi {

    private final RoleService service;

    @Override
    @PreAuthorize("hasAuthority('ROLE:READ')")
    public List<RoleResponse> getAll() {
        return service.findAll();
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:READ')")
    public RoleResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:WRITE')")
    public RoleResponse create(RoleRequest request) {
        return service.create(request);
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:WRITE')")
    public RoleResponse update(Long id, RoleRequest request) {
        return service.update(id, request);
    }

    @Override
    @PreAuthorize("hasAuthority('ROLE:DELETE')")
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
