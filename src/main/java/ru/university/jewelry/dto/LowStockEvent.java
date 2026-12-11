package ru.university.jewelry.dto;

// событие: остаток изделия опустился до порога (рассылается в SSE-ленту как low-stock)
public record LowStockEvent(Long jewelryId, String article, String name, int stockQuantity, int threshold) {
}
