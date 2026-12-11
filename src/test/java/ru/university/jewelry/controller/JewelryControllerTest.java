package ru.university.jewelry.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import ru.university.jewelry.dto.CategoryResponse;
import ru.university.jewelry.dto.CsvImportResult;
import ru.university.jewelry.dto.JewelryFilter;
import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.JewelryResponse;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.report.JewelryImportService;
import ru.university.jewelry.service.JewelryService;

@ExtendWith(MockitoExtension.class)
class JewelryControllerTest {

    @Mock
    private JewelryService service;

    @Mock
    private JewelryImportService importService;

    @InjectMocks
    private JewelryController controller;

    private JewelryResponse sampleResponse;
    private JewelryRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleResponse = new JewelryResponse(
                10L,
                "R-585-0001",
                "Кольцо с бриллиантом",
                new CategoryResponse(1L, "Кольца", null),
                MetalType.GOLD,
                585,
                new BigDecimal("2.50"),
                new BigDecimal("17.0"),
                "бриллиант",
                new BigDecimal("54990.00"),
                3,
                JewelryStatus.AVAILABLE,
                null
        );

        sampleRequest = new JewelryRequest(
                "R-585-0001",
                "Кольцо с бриллиантом",
                1L,
                MetalType.GOLD,
                585,
                new BigDecimal("2.50"),
                new BigDecimal("17.0"),
                "бриллиант",
                new BigDecimal("54990.00"),
                3
        );
    }

    @Test
    @DisplayName("getAll: должен вызывать service.findAll и возвращать страницу")
    void getAll_ShouldReturnPageFromService() {
        Pageable pageable = PageRequest.of(0, 10);
        JewelryFilter filter = new JewelryFilter(1L, MetalType.GOLD, 585, null, null, null, null);
        Page<JewelryResponse> expectedPage = new PageImpl<>(List.of(sampleResponse));

        when(service.findAll(filter, pageable)).thenReturn(expectedPage);

        Page<JewelryResponse> result = controller.getAll(filter, pageable);

        assertEquals(expectedPage, result);
        verify(service).findAll(filter, pageable);
    }

    @Test
    @DisplayName("get: должен вызывать service.findById и возвращать объект")
    void get_ShouldReturnJewelryById() {
        when(service.findById(10L)).thenReturn(sampleResponse);

        JewelryResponse result = controller.get(10L);

        assertEquals(sampleResponse, result);
        verify(service).findById(10L);
    }

    @Test
    @DisplayName("create: должен вызывать service.create и возвращать созданный объект")
    void create_ShouldReturnCreatedJewelry() {
        when(service.create(sampleRequest)).thenReturn(sampleResponse);

        JewelryResponse result = controller.create(sampleRequest);

        assertEquals(sampleResponse, result);
        verify(service).create(sampleRequest);
    }

    @Test
    @DisplayName("update: должен вызывать service.update и возвращать обновленный объект")
    void update_ShouldReturnUpdatedJewelry() {
        when(service.update(sampleRequest, 10L)).thenReturn(sampleResponse);

        JewelryResponse result = controller.update(sampleRequest, 10L);

        assertEquals(sampleResponse, result);
        verify(service).update(sampleRequest, 10L);
    }

    @Test
    @DisplayName("uploadPhoto: должен вызывать service.uploadPhoto и возвращать URL")
    void uploadPhoto_ShouldReturnPhotoUrl() {
        MultipartFile file = new MockMultipartFile("file", "test.png", "image/png", new byte[]{1, 2, 3});
        String expectedUrl = "/jewelry-photos/test.png";

        when(service.uploadPhoto(10L, file)).thenReturn(expectedUrl);

        String result = controller.uploadPhoto(10L, file);

        assertEquals(expectedUrl, result);
        verify(service).uploadPhoto(10L, file);
    }

    @Test
    @DisplayName("importCsv: должен передавать InputStream в importService и возвращать результат")
    void importCsv_WhenValidFile_ShouldReturnImportResult() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        InputStream inputStream = new ByteArrayInputStream("article,name\nR-1,Ring".getBytes());
        CsvImportResult expectedResult = mock(CsvImportResult.class);

        when(file.getInputStream()).thenReturn(inputStream);
        when(importService.importCsv(inputStream)).thenReturn(expectedResult);

        CsvImportResult result = controller.importCsv(file);

        assertEquals(expectedResult, result);
        verify(importService).importCsv(inputStream);
    }

    @Test
    @DisplayName("importCsv: должен оборачивать IOException в UncheckedIOException")
    void importCsv_WhenIOExceptionOccurs_ShouldThrowUncheckedIOException() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException("Ошибка чтения файла"));

        assertThrows(UncheckedIOException.class, () -> controller.importCsv(file));
        verifyNoInteractions(importService);
    }

    @Test
    @DisplayName("delete: должен вызывать service.delete и возвращать 204 No Content")
    void delete_ShouldCallServiceAndReturnNoContent() {
        doNothing().when(service).delete(10L);

        ResponseEntity<Void> response = controller.delete(10L);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());
        verify(service).delete(10L);
    }
}
