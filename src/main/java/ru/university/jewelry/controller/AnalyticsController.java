package ru.university.jewelry.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.AnalyticsApi;
import ru.university.jewelry.dto.AbcItemDTO;
import ru.university.jewelry.dto.StockForecastDTO;
import ru.university.jewelry.dto.TopProductDTO;
import ru.university.jewelry.service.AnalyticsService;

@RestController
@RequiredArgsConstructor
public class AnalyticsController implements AnalyticsApi {

    private final AnalyticsService service;

    @Override
    @PreAuthorize("hasAuthority('REPORT:READ')")
    public List<TopProductDTO> topProducts(LocalDate from, LocalDate to, int limit) {
        return service.topProducts(from, to, limit);
    }

    @Override
    @PreAuthorize("hasAuthority('REPORT:READ')")
    public List<AbcItemDTO> abc(LocalDate from, LocalDate to) {
        return service.abc(from, to);
    }

    @Override
    @PreAuthorize("hasAuthority('REPORT:READ')")
    public List<StockForecastDTO> stockForecast(int days) {
        return service.stockForecast(days);
    }
}
