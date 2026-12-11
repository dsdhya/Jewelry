package ru.university.jewelry.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.UserApi;
import ru.university.jewelry.dto.UserRequest;
import ru.university.jewelry.dto.UserResponse;
import ru.university.jewelry.dto.UserUpdateRequest;
import ru.university.jewelry.service.UserService;

@RestController
@RequiredArgsConstructor
public class UserController implements UserApi {

    private final UserService service;

    @Override
    @PreAuthorize("hasAuthority('USER:WRITE')")
    public UserResponse register(UserRequest request) {
        return service.register(request);
    }

    @Override
    @PreAuthorize("hasAuthority('USER:READ')")
    public List<UserResponse> getAll() {
        return service.findAll();
    }

    @Override
    @PreAuthorize("hasAuthority('USER:READ')")
    public UserResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    @PreAuthorize("hasAuthority('USER:WRITE')")
    public UserResponse update(Long id, UserUpdateRequest request) {
        return service.update(id, request);
    }

    @Override
    @PreAuthorize("hasAuthority('USER:DELETE')")
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
