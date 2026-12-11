package ru.university.jewelry.aspect;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.stream.Collectors;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.ChangePasswordRequest;
import ru.university.jewelry.dto.LoginRequest;
import ru.university.jewelry.util.SecurityUtils;

// сквозное логирование (полное покрытие):
//  - каждый вызов контроллера: кто вызвал, аргументы, результат и время (INFO), ошибка (WARN)
//  - каждый вызов сервисов, импорта и хранилища файлов: аргументы, результат и время (DEBUG)
// пароли в аргументах не логируются
@Slf4j
@Aspect
@Component
public class LoggingAspect {

    private static final int MAX_LENGTH = 300;

    @Pointcut("within(ru.university.jewelry.controller..*)")
    public void controllers() {
    }

    @Pointcut("within(ru.university.jewelry.service..*) || within(ru.university.jewelry.report..*)"
            + " || within(ru.university.jewelry.storage..*)")
    public void services() {
    }

    @Around("controllers()")
    public Object logController(ProceedingJoinPoint joinPoint) throws Throwable {
        String method = methodName(joinPoint);
        log.info("-> {}({}) пользователь={}", method, args(joinPoint.getArgs()), SecurityUtils.currentUsername());
        long start = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            log.info("<- {} за {} мс: {}", method, System.currentTimeMillis() - start, describe(result));
            return result;
        } catch (Throwable e) {
            log.warn("x {} за {} мс: {}: {}", method, System.currentTimeMillis() - start,
                    e.getClass().getSimpleName(), e.getMessage());
            throw e;
        }
    }

    @Around("services()")
    public Object logService(ProceedingJoinPoint joinPoint) throws Throwable {
        if (!log.isDebugEnabled()) {
            return joinPoint.proceed();
        }
        String method = methodName(joinPoint);
        log.debug("   -> {}({})", method, args(joinPoint.getArgs()));
        long start = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            log.debug("   <- {} за {} мс: {}", method, System.currentTimeMillis() - start, describe(result));
            return result;
        } catch (Throwable e) {
            log.debug("   x {} за {} мс: {}: {}", method, System.currentTimeMillis() - start,
                    e.getClass().getSimpleName(), e.getMessage());
            throw e;
        }
    }

    private String methodName(ProceedingJoinPoint joinPoint) {
        return joinPoint.getSignature().getDeclaringType().getSimpleName() + "." + joinPoint.getSignature().getName();
    }

    private String args(Object[] args) {
        return Arrays.stream(args).map(this::describeArg).collect(Collectors.joining(", "));
    }

    private String describeArg(Object arg) {
        if (arg instanceof LoginRequest login) {
            return "LoginRequest[username=" + login.username() + ", password=***]";
        }
        if (arg instanceof ChangePasswordRequest) {
            return "ChangePasswordRequest[***]";
        }
        if (arg instanceof String s && looksLikeToken(s)) {
            return "<token>";
        }
        return describe(arg);
    }

    private String describe(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof MultipartFile file) {
            return "file[" + file.getOriginalFilename() + ", " + file.getSize() + " байт]";
        }
        if (value instanceof byte[] bytes) {
            return "byte[" + bytes.length + "]";
        }
        if (value instanceof InputStream) {
            return "InputStream";
        }
        if (value instanceof ServletRequest || value instanceof ServletResponse) {
            return value.getClass().getSimpleName();
        }
        if (value instanceof Page<?> page) {
            return "Page[" + page.getNumberOfElements() + " из " + page.getTotalElements() + "]";
        }
        if (value instanceof Collection<?> collection) {
            return value.getClass().getSimpleName() + "[size=" + collection.size() + "]";
        }
        if (value instanceof ResponseEntity<?> response) {
            return "ResponseEntity[" + response.getStatusCode() + ", " + describe(response.getBody()) + "]";
        }
        return truncate(String.valueOf(value));
    }

    // JWT состоит из трёх частей через точку и начинается с eyJ
    private boolean looksLikeToken(String s) {
        return s.startsWith("eyJ") && s.chars().filter(c -> c == '.').count() == 2;
    }

    private String truncate(String s) {
        return s.length() > MAX_LENGTH ? s.substring(0, MAX_LENGTH) + "...(" + s.length() + " символов)" : s;
    }
}
