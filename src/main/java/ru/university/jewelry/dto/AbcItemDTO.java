package ru.university.jewelry.dto;

import java.math.BigDecimal;

// ABC-анализ: A - изделия, дающие первые 80% выручки, B - следующие 15%, C - остальные 5% и «зависшие»
public record AbcItemDTO(
        Long jewelryId,
        String article,
        String name,
        BigDecimal revenue,
        BigDecimal sharePercent,
        BigDecimal cumulativePercent,
        String abcClass) {
}
