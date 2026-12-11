package ru.university.jewelry.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// прогноз, когда изделие закончится: остаток / средние продажи в день за последние N дней.
// daysLeft и forecastDate = null, если за период продаж не было
public record StockForecastDTO(
        Long jewelryId,
        String article,
        String name,
        int stockQuantity,
        int soldInPeriod,
        BigDecimal avgSoldPerDay,
        Integer daysLeft,
        LocalDate forecastDate,
        boolean lowStock) {
}
