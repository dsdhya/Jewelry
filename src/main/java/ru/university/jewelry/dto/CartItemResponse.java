package ru.university.jewelry.dto;

import java.math.BigDecimal;

import ru.university.jewelry.model.JewelryStatus;

// available=false - изделие сняли с продажи или на складе меньше, чем в корзине
public record CartItemResponse(
        Long jewelryId,
        String article,
        String name,
        BigDecimal price,
        int quantity,
        BigDecimal subtotal,
        int stockQuantity,
        JewelryStatus status,
        boolean available) {
}
