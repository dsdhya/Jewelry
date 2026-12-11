package ru.university.jewelry.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.ChangePasswordRequest;
import ru.university.jewelry.dto.UserRequest;
import ru.university.jewelry.dto.UserResponse;
import ru.university.jewelry.dto.UserUpdateRequest;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Role;
import ru.university.jewelry.model.User;
import ru.university.jewelry.repository.CartRepository;
import ru.university.jewelry.repository.OrderRepository;
import ru.university.jewelry.repository.RoleRepository;
import ru.university.jewelry.repository.TokenRepository;
import ru.university.jewelry.repository.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    // пароль покупателя по умолчанию, меняется через PUT /api/auth/change_password
    private static final String DEFAULT_BUYER_PASSWORD = "user";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TokenRepository tokenRepository;
    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final PasswordEncoder passwordEncoder;

    // регистрация покупателя: логин = email, роль USER
    @Transactional
    public UserResponse register(UserRequest request) {
        if (userRepository.existsByEmail(request.email()) || userRepository.existsByUsername(request.email())) {
            throw new BusinessException("Пользователь с email " + request.email() + " уже зарегистрирован");
        }
        Set<Role> roles = new HashSet<>();
        roleRepository.findByTitle("USER").ifPresent(roles::add);

        User user = User.builder()
                .username(request.email())
                .password(passwordEncoder.encode(DEFAULT_BUYER_PASSWORD))
                .fullName(request.fullName())
                .email(request.email())
                .phone(request.phone())
                .roles(roles)
                .build();
        User saved = userRepository.save(user);
        log.info("Зарегистрирован покупатель id={} ({})", saved.getId(), saved.getEmail());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request) {
        User user = getEntity(id);
        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new BusinessException("Email " + request.email() + " уже занят другим пользователем");
        }
        user.setFullName(request.fullName());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        if (request.roles() != null) {
            user.setRoles(resolveRoles(request.roles()));
        }
        // заблокированному пользователю сразу отзываем refresh-токены
        if (!user.isEnabled()) {
            tokenRepository.deleteByUser(user);
        }
        log.info("Пользователь id={} обновлён: enabled={}, роли={}", id, user.isEnabled(), roleTitles(user));
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void delete(Long id) {
        User user = getEntity(id);
        if (orderRepository.existsByUserId(id)) {
            throw new BusinessException("Нельзя удалить пользователя " + user.getUsername()
                    + ": у него есть заказы. Заблокируйте его (enabled=false)");
        }
        tokenRepository.deleteByUser(user);
        cartRepository.deleteByUserId(id);
        userRepository.delete(user);
        log.info("Пользователь id={} ({}) удалён", id, user.getUsername());
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessException("Новый пароль и подтверждение не совпадают");
        }
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Пользователь " + username + " не найден"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            log.warn("Неверный текущий пароль при смене пароля пользователем {}", username);
            throw new BusinessException("Текущий пароль указан неверно");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        log.info("Пользователь {} сменил пароль", username);
    }

    public User getEntity(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Пользователь с id=" + id + " не найден"));
    }

    private Set<Role> resolveRoles(Set<String> titles) {
        Set<Role> roles = new HashSet<>();
        for (String title : titles) {
            roles.add(roleRepository.findByTitle(title.trim().toUpperCase())
                    .orElseThrow(() -> new NotFoundException("Роль " + title + " не найдена")));
        }
        return roles;
    }

    private Set<String> roleTitles(User user) {
        return user.getRoles().stream().map(Role::getAuthority).collect(Collectors.toSet());
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(),
                user.getPhone(), user.isEnabled(), roleTitles(user), user.getCreatedAt());
    }
}
