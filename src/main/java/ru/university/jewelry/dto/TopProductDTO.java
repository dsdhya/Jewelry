package ru.university.jewelry.dto;

import java.math.BigDecimal;

public record TopProductDTO(
        Long jewelryId,
        String article,
        String name,
        String category,
        int quantitySold,
        BigDecimal revenue) {
}
