package ru.university.jewelry.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ru.university.jewelry.dto.ChangePasswordRequest;
import ru.university.jewelry.dto.LoginRequest;
import ru.university.jewelry.dto.LoginResponse;
import ru.university.jewelry.dto.RegisterRequest;
import ru.university.jewelry.dto.UserLoggedDto;
import ru.university.jewelry.dto.UserResponse;
import ru.university.jewelry.exception.UnauthorizedException;
import ru.university.jewelry.service.AuthService;
import ru.university.jewelry.service.UserService;

@Tag(name = "Authentication", description = "API для аутентификации и управления сессиями")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthenticationController {
    private final AuthService authService;
    private final UserService userService;

    @Operation(summary = "Логин пользователя", description = "Аутентификация по логину и паролю. "
            + "Access- и refresh-токены приходят в HttpOnly-cookies, в БД сохраняется только хэш refresh-токена.")
    @ApiResponse(responseCode = "200", description = "Успешная аутентификация")
    @ApiResponse(responseCode = "401", description = "Неверный логин или пароль")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest loginRequest) {
        return authService.login(loginRequest);
    }

    @Operation(summary = "Регистрация покупателя", description = "Публичная регистрация новой учётной записи с ролью USER")
    @ApiResponse(responseCode = "201", description = "Пользователь создан")
    @ApiResponse(responseCode = "400", description = "Логин/email уже заняты или некорректные данные")
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @Operation(summary = "Обновление токенов", description = "Выдаёт новую пару токенов по refresh-токену из cookie. "
            + "Старый refresh-токен после этого отзывается (ротация).")
    @ApiResponse(responseCode = "200", description = "Токены успешно обновлены")
    @ApiResponse(responseCode = "401", description = "Refresh-токен отсутствует, недействителен или отозван")
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshToken(
            @CookieValue(name = "refresh_token", required = false) String refreshToken) {
        if (refreshToken == null) {
            throw new UnauthorizedException("Refresh-токен не передан");
        }
        return authService.refresh(refreshToken);
    }

    @Operation(summary = "Выход из системы", description = "Отзывает refresh-токены пользователя и удаляет cookies")
    @ApiResponse(responseCode = "200", description = "Сессия завершена")
    @PostMapping("/logout")
    public ResponseEntity<LoginResponse> logout(
            @CookieValue(name = "refresh_token", required = false) String refreshToken) {
        return authService.logout(refreshToken);
    }

    @Operation(summary = "Информация о пользователе", description = "Получение данных текущего аутентифицированного пользователя", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Данные пользователя")
    @ApiResponse(responseCode = "401", description = "Требуется аутентификация")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/info")
    public ResponseEntity<UserLoggedDto> userLoggedInfo() {
        return ResponseEntity.ok(authService.getUserLoggedInfo());
    }

    @Operation(summary = "Смена пароля текущего пользователя")
    @ApiResponse(responseCode = "200", description = "Пароль изменён")
    @ApiResponse(responseCode = "400", description = "Неверный текущий пароль или пароли не совпадают")
    @PreAuthorize("isAuthenticated()")
    @PutMapping("/change_password")
    public ResponseEntity<String> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(authService.getUserLoggedInfo().username(), request);
        return ResponseEntity.ok("пароль успешно изменен");
    }
}
