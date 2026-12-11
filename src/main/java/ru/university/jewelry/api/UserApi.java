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
import ru.university.jewelry.dto.UserRequest;
import ru.university.jewelry.dto.UserResponse;
import ru.university.jewelry.dto.UserUpdateRequest;

@RequestMapping("/api/users")
@Tag(name = "Пользователи")
public interface UserApi {

    @Operation(summary = "Зарегистрировать покупателя (логин = email, пароль по умолчанию user, роль USER)")
    @PostMapping
    UserResponse register(@RequestBody @Valid UserRequest request);

    @Operation(summary = "Список пользователей")
    @GetMapping
    List<UserResponse> getAll();

    @Operation(summary = "Пользователь по id")
    @GetMapping("/{id}")
    UserResponse get(@PathVariable Long id);

    @Operation(summary = "Изменить пользователя: контакты, блокировка (enabled), роли")
    @PutMapping("/{id}")
    UserResponse update(@PathVariable Long id, @RequestBody @Valid UserUpdateRequest request);

    @Operation(summary = "Удалить пользователя (если у него нет заказов)")
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id);
}
