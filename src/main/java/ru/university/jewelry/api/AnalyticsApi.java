package ru.university.jewelry.api;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ru.university.jewelry.dto.AbcItemDTO;
import ru.university.jewelry.dto.StockForecastDTO;
import ru.university.jewelry.dto.TopProductDTO;

@RequestMapping("/api/analytics")
@Tag(name = "Аналитика")
public interface AnalyticsApi {

    @Operation(summary = "Топ изделий по выручке за период (по оплаченным заказам)")
    @GetMapping("/top-products")
    List<TopProductDTO> topProducts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit);

    @Operation(summary = "ABC-анализ изделий: A - 80% выручки, B - 15%, C - 5% и «зависшие»")
    @GetMapping("/abc")
    List<AbcItemDTO> abc(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to);

    @Operation(summary = "Прогноз, когда закончится каждое изделие (по средней скорости продаж за days дней)")
    @GetMapping("/stock-forecast")
    List<StockForecastDTO> stockForecast(@RequestParam(defaultValue = "30") int days);
}
