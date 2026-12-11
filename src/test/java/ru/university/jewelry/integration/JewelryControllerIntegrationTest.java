package ru.university.jewelry.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ru.university.jewelry.config.AppPropertiesConfig;
import ru.university.jewelry.controller.JewelryController;
import ru.university.jewelry.dto.CategoryResponse;
import ru.university.jewelry.dto.CsvImportResult;
import ru.university.jewelry.dto.JewelryFilter;
import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.JewelryResponse;
import ru.university.jewelry.jwt.JwtAuthFilter;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.report.JewelryImportService;
import ru.university.jewelry.service.JewelryService;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest(controllers = JewelryController.class, excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
        JwtAuthFilter.class, AppPropertiesConfig.class }))
@WithMockUser(username = "admin", authorities = { "JEWELRY:READ", "JEWELRY:WRITE", "JEWELRY:DELETE" })
class JewelryControllerIntegrationTest {

    private static final String BASE_URL = "/api/jewelry";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JewelryService service;

    @MockitoBean
    private JewelryImportService importService;

    @MockitoBean
    private CacheManager cacheManager;

    private JewelryResponse sampleResponse(Long id, String name) {
        return new JewelryResponse(
                id,
                "R-585-0001",
                name,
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
    }

    @Test
    @DisplayName("POST /api/jewelry: должен вернуть 200 OK при валидном запросе")
    void create_WhenValidRequest_ShouldReturn200() throws Exception {
        JewelryRequest request = new JewelryRequest(
                "R-585-0001",
                "Кольцо с бриллиантом",
                1L,
                MetalType.GOLD,
                585,
                new BigDecimal("2.50"),
                new BigDecimal("17.0"),
                "бриллиант",
                new BigDecimal("54990.00"),
                3);
        JewelryResponse response = sampleResponse(10L, "Кольцо с бриллиантом");

        when(service.create(any(JewelryRequest.class))).thenReturn(response);

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.name").value("Кольцо с бриллиантом"))
                .andExpect(jsonPath("$.article").value("R-585-0001"))
                .andExpect(jsonPath("$.price").value(54990.00));
    }

    @Test
    @DisplayName("POST /api/jewelry: должен вернуть 400 Bad Request при невалидных полях")
    void create_WhenInvalidRequest_ShouldReturn400() throws Exception {
        JewelryRequest invalidRequest = new JewelryRequest(
                "   ",
                "   ",
                null,
                null,
                null,
                new BigDecimal("-1.00"),
                null,
                null,
                new BigDecimal("-10.00"),
                -1);

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("POST /api/jewelry: кастомная валидация @ValidHallmark - серебро 585 -> 400")
    void create_WhenHallmarkInvalidForMetal_ShouldReturn400() throws Exception {
        JewelryRequest request = new JewelryRequest(
                "R-925-0009",
                "Серебряное кольцо",
                1L,
                MetalType.SILVER,
                585,
                new BigDecimal("2.00"),
                null,
                null,
                new BigDecimal("3000.00"),
                1);

        mockMvc.perform(post(BASE_URL)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages[0]").value(org.hamcrest.Matchers.startsWith("hallmark:")));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("GET /api/jewelry: должен корректно парсить параметры фильтрации и пагинации")
    void getAll_ShouldPassFiltersToService() throws Exception {
        JewelryResponse item = sampleResponse(1L, "Кольцо золотое");
        when(service.findAll(any(JewelryFilter.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get(BASE_URL)
                        .param("categoryId", "1")
                        .param("metal", "GOLD")
                        .param("hallmark", "585")
                        .param("minPrice", "1000")
                        .param("maxPrice", "100000")
                        .param("page", "0")
                        .param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Кольцо золотое"));
    }

    @Test
    @DisplayName("GET /api/jewelry/{id}: должен возвращать карточку изделия")
    void get_ShouldReturnJewelry() throws Exception {
        when(service.findById(10L)).thenReturn(sampleResponse(10L, "Кольцо с бриллиантом"));

        mockMvc.perform(get(BASE_URL + "/{id}", 10L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.name").value("Кольцо с бриллиантом"));
    }

    @Test
    @DisplayName("PUT /api/jewelry/{id}: должен обновлять изделие")
    void update_ShouldReturnUpdatedJewelry() throws Exception {
        JewelryRequest request = new JewelryRequest(
                "R-585-0001",
                "Обновленное кольцо",
                1L,
                MetalType.GOLD,
                585,
                new BigDecimal("3.00"),
                new BigDecimal("17.5"),
                "изумруд",
                new BigDecimal("65000.00"),
                5);
        JewelryResponse response = sampleResponse(10L, "Обновленное кольцо");

        when(service.update(any(JewelryRequest.class), eq(10L))).thenReturn(response);

        mockMvc.perform(put(BASE_URL + "/{id}", 10L)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.name").value("Обновленное кольцо"));
    }

    @Test
    @DisplayName("POST /api/jewelry/{id}/photo: должен принимать MultipartFile")
    void uploadPhoto_ShouldReturnUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "ring.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                "fake-image-content".getBytes());

        when(service.uploadPhoto(eq(10L), any())).thenReturn("/jewelry-photos/ring.jpg");

        mockMvc.perform(multipart(BASE_URL + "/{id}/photo", 10L)
                        .file(file)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string("/jewelry-photos/ring.jpg"));
    }

    @Test
    @DisplayName("POST /api/jewelry/import: должен принимать CSV файл и возвращать CsvImportResult")
    void importCsv_ShouldReturnImportResult() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "catalog.csv",
                "text/csv",
                "article,name\nR-1,Ring".getBytes());
        CsvImportResult importResult = mock(CsvImportResult.class);
        when(importService.importCsv(any(InputStream.class))).thenReturn(importResult);

        mockMvc.perform(multipart(BASE_URL + "/import")
                        .file(file)
                        .with(csrf()))
                .andExpect(status().isOk());

        verify(importService).importCsv(any(InputStream.class));
    }

    @Test
    @DisplayName("DELETE /api/jewelry/{id}: должен вернуть 204 No Content")
    void delete_ShouldReturn204() throws Exception {
        doNothing().when(service).delete(10L);

        mockMvc.perform(delete(BASE_URL + "/{id}", 10L)
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }
}
