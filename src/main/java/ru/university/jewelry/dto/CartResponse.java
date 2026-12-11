package ru.university.jewelry.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CartResponse(
        Long id,
        Long userId,
        String username,
        List<CartItemResponse> items,
        int totalQuantity,
        BigDecimal totalAmount,
        LocalDateTime updatedAt) {
}
