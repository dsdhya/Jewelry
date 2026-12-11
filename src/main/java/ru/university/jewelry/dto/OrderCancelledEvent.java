package ru.university.jewelry.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// событие отмены заказа: публикуется после отмены и рассылается в SSE-ленту
public record OrderCancelledEvent(
        Long orderId,
        Long userId,
        String reason,
        String cancelledBy,
        BigDecimal refundAmount,
        LocalDateTime cancelledAt) {
}
