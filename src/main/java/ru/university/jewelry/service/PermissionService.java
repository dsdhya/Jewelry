package ru.university.jewelry.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.PermissionRequest;
import ru.university.jewelry.dto.PermissionResponse;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Permission;
import ru.university.jewelry.repository.PermissionRepository;
import ru.university.jewelry.repository.RoleRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class PermissionService {

    private final PermissionRepository repository;
    private final RoleRepository roleRepository;

    @Transactional(readOnly = true)
    public List<PermissionResponse> findAll() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(Permission::getAuthority))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PermissionResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional
    public PermissionResponse create(PermissionRequest request) {
        String permission = request.permission().toLowerCase();
        String operation = request.operation().toLowerCase();
        if (repository.existsByPermissionAndOperation(permission, operation)) {
            throw new BusinessException("Право " + permission + ":" + operation + " уже существует");
        }
        Permission saved = repository.save(Permission.builder().permission(permission).operation(operation).build());
        log.info("Создано право id={} {}", saved.getId(), saved.getAuthority());
        return toResponse(saved);
    }

    @Transactional
    public PermissionResponse update(Long id, PermissionRequest request) {
        Permission entity = getEntity(id);
        String permission = request.permission().toLowerCase();
        String operation = request.operation().toLowerCase();
        repository.findByPermissionAndOperation(permission, operation)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new BusinessException("Право " + permission + ":" + operation + " уже существует");
                });
        String old = entity.getAuthority();
        entity.setPermission(permission);
        entity.setOperation(operation);
        log.info("Право id={} изменено: {} -> {}", id, old, entity.getAuthority());
        return toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Permission entity = getEntity(id);
        if (roleRepository.existsByPermissionsId(id)) {
            throw new BusinessException("Нельзя удалить право " + entity.getAuthority() + ": оно назначено ролям");
        }
        repository.delete(entity);
        log.info("Право id={} {} удалено", id, entity.getAuthority());
    }

    public Permission getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Право с id=" + id + " не найдено"));
    }

    public PermissionResponse toResponse(Permission p) {
        return new PermissionResponse(p.getId(), p.getPermission(), p.getOperation(), p.getAuthority());
    }
}
