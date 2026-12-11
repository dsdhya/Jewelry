package ru.university.jewelry.service;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.PermissionResponse;
import ru.university.jewelry.dto.RoleRequest;
import ru.university.jewelry.dto.RoleResponse;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Permission;
import ru.university.jewelry.model.Role;
import ru.university.jewelry.repository.RoleRepository;
import ru.university.jewelry.repository.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoleService {

    private final RoleRepository repository;
    private final UserRepository userRepository;
    private final PermissionService permissionService;

    @Transactional(readOnly = true)
    public List<RoleResponse> findAll() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(Role::getTitle))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RoleResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional
    public RoleResponse create(RoleRequest request) {
        String title = request.title().toUpperCase();
        if (repository.existsByTitle(title)) {
            throw new BusinessException("Роль " + title + " уже существует");
        }
        Role saved = repository.save(Role.builder()
                .title(title)
                .permissions(resolvePermissions(request.permissionIds()))
                .build());
        log.info("Создана роль id={} {} с правами {}", saved.getId(), title, authorities(saved));
        return toResponse(saved);
    }

    @Transactional
    public RoleResponse update(Long id, RoleRequest request) {
        Role role = getEntity(id);
        String title = request.title().toUpperCase();
        if (repository.existsByTitleAndIdNot(title, id)) {
            throw new BusinessException("Роль " + title + " уже существует");
        }
        role.setTitle(title);
        role.setPermissions(resolvePermissions(request.permissionIds()));
        log.info("Роль id={} изменена: {} с правами {}", id, title, authorities(role));
        return toResponse(repository.save(role));
    }

    @Transactional
    public void delete(Long id) {
        Role role = getEntity(id);
        if (userRepository.existsByRolesId(id)) {
            throw new BusinessException("Нельзя удалить роль " + role.getTitle() + ": она назначена пользователям");
        }
        repository.delete(role);
        log.info("Роль id={} {} удалена", id, role.getTitle());
    }

    private Role getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Роль с id=" + id + " не найдена"));
    }

    private Set<Permission> resolvePermissions(Set<Long> ids) {
        Set<Permission> permissions = new HashSet<>();
        if (ids != null) {
            ids.forEach(permissionId -> permissions.add(permissionService.getEntity(permissionId)));
        }
        return permissions;
    }

    private List<String> authorities(Role role) {
        return role.getPermissions().stream().map(Permission::getAuthority).sorted().toList();
    }

    private RoleResponse toResponse(Role role) {
        List<PermissionResponse> permissions = role.getPermissions().stream()
                .sorted(Comparator.comparing(Permission::getAuthority))
                .map(permissionService::toResponse)
                .toList();
        return new RoleResponse(role.getId(), role.getTitle(), permissions);
    }
}
