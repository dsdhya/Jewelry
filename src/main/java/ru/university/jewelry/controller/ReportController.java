package ru.university.jewelry.controller;

import java.time.LocalDate;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.ReportApi;
import ru.university.jewelry.dto.SalesReportDTO;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.service.ReportService;

@RestController
@RequiredArgsConstructor
public class ReportController implements ReportApi {

    private final ReportService service;

    @Override
    @PreAuthorize("hasAuthority('REPORT:READ')")
    public SalesReportDTO sales(LocalDate from, LocalDate to) {
        return service.sales(from, to);
    }

    @Override
    @PreAuthorize("hasAuthority('REPORT:READ')")
    public ResponseEntity<byte[]> exportSales(LocalDate from, LocalDate to, String format) {
        boolean csv = "csv".equalsIgnoreCase(format);
        if (!csv && !"xlsx".equalsIgnoreCase(format)) {
            throw new BusinessException("Неизвестный формат " + format + ": допустимо xlsx или csv");
        }
        byte[] file = csv ? service.exportSalesCsv(from, to) : service.exportSalesXlsx(from, to);
        String fileName = "sales-report_" + LocalDate.now() + (csv ? ".csv" : ".xlsx");
        MediaType type = csv
                ? new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8)
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .contentType(type)
                .contentLength(file.length)
                .body(file);
    }
}
