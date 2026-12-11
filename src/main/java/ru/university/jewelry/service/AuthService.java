package ru.university.jewelry.service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.LoginRequest;
import ru.university.jewelry.dto.LoginResponse;
import ru.university.jewelry.dto.RegisterRequest;
import ru.university.jewelry.dto.UserLoggedDto;
import ru.university.jewelry.dto.UserResponse;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.exception.UnauthorizedException;
import ru.university.jewelry.jwt.JwtTokenProvider;
import ru.university.jewelry.mapper.UserMapper;
import ru.university.jewelry.model.Role;
import ru.university.jewelry.model.Token;
import ru.university.jewelry.model.TokenType;
import ru.university.jewelry.model.User;
import ru.university.jewelry.repository.RoleRepository;
import ru.university.jewelry.repository.TokenRepository;
import ru.university.jewelry.repository.UserRepository;
import ru.university.jewelry.util.CookieUtil;
import ru.university.jewelry.util.TokenHasher;

// access-токен на сервере не хранится (проверяется только по подписи и сроку),
// refresh-токен хранится только как SHA-256 хэш и при каждом обновлении заменяется новым (ротация)
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {
    @Value("${app.jwt.access_token.duration.minute}")
    private long accessTokenDurationMinute;
    @Value("${app.jwt.access_token.duration.second}")
    private long accessTokenDurationSecond;
    @Value("${app.jwt.refresh_token.duration.day}")
    private long refreshTokenDurationDay;
    @Value("${app.jwt.refresh_token.duration.second}")
    private long refreshTokenDurationSecond;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TokenRepository tokenRepository;
    private final JwtTokenProvider tokenProvider;
    private final CookieUtil cookieUtil;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;

    // публичная самостоятельная регистрация покупателя (всегда с ролью USER)
    @Transactional
    public UserResponse register(RegisterRequest req) {
        if (userRepository.findByUsername(req.username()).isPresent()) {
            throw new BusinessException("Логин " + req.username() + " уже занят");
        }
        if (userRepository.existsByEmail(req.email())) {
            throw new BusinessException("Email " + req.email() + " уже зарегистрирован");
        }
        Role userRole = roleRepository.findByTitle("USER")
                .orElseThrow(() -> new BusinessException("Роль USER не найдена"));

        User user = User.builder()
                .username(req.username().trim())
                .password(passwordEncoder.encode(req.password()))
                .fullName(req.fullName().trim())
                .email(req.email().trim())
                .phone(req.phone())
                .enabled(true)
                .roles(new java.util.HashSet<>(Set.of(userRole)))
                .build();
        User saved = userRepository.save(user);
        log.info("Зарегистрирован новый пользователь id={} ({})", saved.getId(), saved.getUsername());
        return new UserResponse(
                saved.getId(),
                saved.getUsername(),
                saved.getFullName(),
                saved.getEmail(),
                saved.getPhone(),
                saved.isEnabled(),
                roleNames(saved),
                saved.getCreatedAt());
    }

    @Transactional
    public ResponseEntity<LoginResponse> login(LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.username(), loginRequest.password()));

        User user = findUser(loginRequest.username());
        // при новом входе старые refresh-токены пользователя отзываются
        revokeAllTokensOfUser(user);

        HttpHeaders headers = issueTokens(user);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        log.info("Пользователь {} вошёл в систему, выданы новые токены", user.getUsername());
        return ResponseEntity.ok().headers(headers).body(new LoginResponse(true, roleNames(user).toString()));
    }

    @Transactional
    public ResponseEntity<LoginResponse> refresh(String refreshToken) {
        Token stored = findActiveRefreshToken(refreshToken);
        User user = stored.getUser();

        // ротация: старый refresh больше нельзя использовать
        stored.setDisabled(true);
        tokenRepository.save(stored);

        HttpHeaders headers = issueTokens(user);
        log.info("Токены пользователя {} обновлены по refresh-токену", user.getUsername());
        return ResponseEntity.ok().headers(headers).body(new LoginResponse(true, roleNames(user).toString()));
    }

    @Transactional
    public ResponseEntity<LoginResponse> logout(String refreshToken) {
        SecurityContextHolder.clearContext();

        if (refreshToken != null && !refreshToken.isBlank()) {
            tokenRepository.findByTokenHash(TokenHasher.sha256(refreshToken)).ifPresent(token -> {
                revokeAllTokensOfUser(token.getUser());
                log.info("Пользователь {} вышел из системы, refresh-токены отозваны", token.getUser().getUsername());
            });
        } else {
            log.info("Выход без refresh-токена: удаляются только cookies");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, cookieUtil.deleteAccessTokenCookie().toString());
        headers.add(HttpHeaders.SET_COOKIE, cookieUtil.deleteRefreshTokenCookie().toString());
        return ResponseEntity.ok().headers(headers).body(new LoginResponse(false, "Logged out successfully"));
    }

    @Transactional(readOnly = true)
    public UserLoggedDto getUserLoggedInfo() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken)
            throw new UnauthorizedException("Пользователь не аутентифицирован");

        return UserMapper.userToUserLoggedDto(findUser(authentication.getName()));
    }

    // выдаёт новую пару токенов: access только в cookie, refresh в cookie + хэш в БД
    private HttpHeaders issueTokens(User user) {
        String accessToken = tokenProvider.generateAccessToken(
                Map.of("roles", roleNames(user)), accessTokenDurationMinute, ChronoUnit.MINUTES, user);
        String refreshToken = tokenProvider.generateRefreshToken(refreshTokenDurationDay, ChronoUnit.DAYS, user);

        tokenRepository.save(Token.builder()
                .type(TokenType.REFRESH)
                .tokenHash(TokenHasher.sha256(refreshToken))
                .expiryDate(tokenProvider.getExpiryDateFromToken(refreshToken))
                .disabled(false)
                .user(user)
                .build());

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE,
                cookieUtil.createAccessTokenCookie(accessToken, accessTokenDurationSecond).toString());
        headers.add(HttpHeaders.SET_COOKIE,
                cookieUtil.createRefreshTokenCookie(refreshToken, refreshTokenDurationSecond).toString());
        return headers;
    }

    private Token findActiveRefreshToken(String refreshToken) {
        if (!tokenProvider.validateToken(refreshToken)) {
            log.warn("Попытка обновления с недействительным refresh-токеном (подпись или срок)");
            throw new UnauthorizedException("Refresh-токен недействителен");
        }
        Token stored = tokenRepository.findByTokenHash(TokenHasher.sha256(refreshToken))
                .orElseThrow(() -> {
                    log.warn("Refresh-токен не найден в БД");
                    return new UnauthorizedException("Refresh-токен не найден");
                });
        if (stored.isDisabled() || stored.getExpiryDate().isBefore(LocalDateTime.now())) {
            log.warn("Попытка использовать отозванный или просроченный refresh-токен пользователя {}",
                    stored.getUser().getUsername());
            throw new UnauthorizedException("Refresh-токен отозван или просрочен");
        }
        return stored;
    }

    // просроченные токены удаляются, действующие помечаются отозванными
    private void revokeAllTokensOfUser(User user) {
        for (Token token : tokenRepository.findByUser(user)) {
            if (token.getExpiryDate().isBefore(LocalDateTime.now())) {
                tokenRepository.delete(token);
            } else if (!token.isDisabled()) {
                token.setDisabled(true);
                tokenRepository.save(token);
            }
        }
    }

    private User findUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Пользователь " + username + " не найден"));
    }

    private Set<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::getAuthority).collect(Collectors.toSet());
    }
}
