package ru.university.jewelry.exception;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

// единая обработка ошибок: каждый ответ с ошибкой логируется
// (4xx - уровень WARN с причиной, 5xx - ERROR со стектрейсом)
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleNotFound(NotFoundException e,
            HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, List.of(e.getMessage()), request);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleBusiness(BusinessException e,
            HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, List.of(e.getMessage()), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleValidation(MethodArgumentNotValidException e,
            HttpServletRequest request) {
        List<String> messages = new ArrayList<>(e.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .toList());
        // ошибки уровня класса (например, кастомных аннотаций без привязки к полю)
        e.getBindingResult().getGlobalErrors().forEach(err -> messages.add(err.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, messages, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleMethodValidation(
            HandlerMethodValidationException e, HttpServletRequest request) {
        List<String> messages = e.getAllErrors().stream()
                .map(err -> err.getDefaultMessage())
                .toList();
        return build(HttpStatus.BAD_REQUEST, messages, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleNotReadable(HttpMessageNotReadableException e,
            HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, List.of("Некорректное тело запроса (JSON)"), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST,
                List.of("Некорректное значение параметра " + e.getName() + ": " + e.getValue()), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleMaxUpload(MaxUploadSizeExceededException e,
            HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, List.of("Файл слишком большой (максимум 10 МБ)"), request);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleUnauthorized(UnauthorizedException e,
            HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, List.of(e.getMessage()), request);
    }

    // неверный логин/пароль или заблокированный пользователь при входе
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleAuthentication(AuthenticationException e,
            HttpServletRequest request) {
        log.warn("Неудачная попытка входа: {}", e.getMessage());
        return build(HttpStatus.UNAUTHORIZED, List.of("Неверный логин или пароль"), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleAccessDenied(AccessDeniedException e,
            HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, List.of("Недостаточно прав для выполнения операции"), request);
    }

    // клиент закрыл SSE-соединение - это не ошибка, отвечать уже некому
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncNotUsable(AsyncRequestNotUsableException e) {
        log.debug("SSE-клиент отключился: {}", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ru.university.jewelry.dto.ErrorResponse> handleOther(Exception e,
            HttpServletRequest request) {
        // стандартные исключения Spring MVC (404 нет ресурса, 405 не тот метод и т.п.) уже знают свой статус
        if (e instanceof ErrorResponse springError) {
            HttpStatusCode code = springError.getStatusCode();
            HttpStatus status = HttpStatus.resolve(code.value());
            return build(status != null ? status : HttpStatus.BAD_REQUEST, List.of(e.getMessage()), request);
        }
        log.error("Необработанная ошибка {} {}", request.getMethod(), request.getRequestURI(), e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, List.of("Внутренняя ошибка сервера"), request);
    }

    private ResponseEntity<ru.university.jewelry.dto.ErrorResponse> build(HttpStatus status, List<String> messages,
            HttpServletRequest request) {
        if (status.is4xxClientError()) {
            log.warn("{} {} -> {} {}", request.getMethod(), request.getRequestURI(), status.value(), messages);
        }
        ru.university.jewelry.dto.ErrorResponse body = new ru.university.jewelry.dto.ErrorResponse(
                status.value(), status.getReasonPhrase(), messages, LocalDateTime.now());
        return ResponseEntity.status(status).body(body);
    }
}
