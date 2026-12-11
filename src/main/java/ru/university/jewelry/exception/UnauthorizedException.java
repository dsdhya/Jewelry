package ru.university.jewelry.exception;

// нет или недействительны учётные данные / refresh-токен -> 401
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
