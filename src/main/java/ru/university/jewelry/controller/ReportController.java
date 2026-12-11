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
    public ResponseEntity<byte[]> exportSales(LocalDate from, LocalDate to) {
        byte[] csv = service.exportSalesCsv(from, to);
        String fileName = "sales-report_" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .contentLength(csv.length)
                .body(csv);
    }
}
