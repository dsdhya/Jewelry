package ru.university.jewelry.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Objects;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.JewelryResponse;
import ru.university.jewelry.model.Category;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.repository.CategoryRepository;
import ru.university.jewelry.repository.JewelryRepository;
import ru.university.jewelry.storage.StorageService;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fulltestdb;DB_CLOSE_DELAY=-1",
        "app.storage.root-dir=${java.io.tmpdir}/jewelry-full-test-storage"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(username = "admin", authorities = {
        "JEWELRY:READ",
        "JEWELRY:WRITE",
        "JEWELRY:DELETE"
})
class JewelryFullIntegrationTest {

    private static final String BASE_URL = "/api/jewelry";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JewelryRepository jewelryRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private CacheManager cacheManager;

    @MockitoBean
    private StorageService storageService;

    private Category savedCategory;

    @BeforeEach
    void setUp() {
        jewelryRepository.deleteAll();
        categoryRepository.deleteAll();

        if (cacheManager.getCache("jewelry") != null) {
            Objects.requireNonNull(cacheManager.getCache("jewelry")).clear();
        }

        Category category = new Category();
        category.setName("Кольца");
        savedCategory = categoryRepository.save(category);
    }

    private RequestPostProcessor adminUser() {
        return user("admin").authorities(
                new SimpleGrantedAuthority("JEWELRY:READ"),
                new SimpleGrantedAuthority("JEWELRY:WRITE"),
                new SimpleGrantedAuthority("JEWELRY:DELETE"));
    }

    @Test
    @DisplayName("Полный цикл: создание -> поиск по спецификации -> обновление -> фото -> удаление")
    void fullCrudAndSpecificationFlow() throws Exception {
        // 1. Создание изделия
        JewelryRequest createRequest = new JewelryRequest(
                "R-585-7771",
                "Кольцо Золотое Сияние",
                savedCategory.getId(),
                MetalType.GOLD,
                585,
                new BigDecimal("2.80"),
                new BigDecimal("17.5"),
                "бриллиант",
                new BigDecimal("49900.00"),
                5);

        String responseJson = mockMvc.perform(post(BASE_URL)
                        .with(adminUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Кольцо Золотое Сияние"))
                .andExpect(jsonPath("$.category.name").value("Кольца"))
                .andReturn().getResponse().getContentAsString();

        JewelryResponse created = objectMapper.readValue(responseJson, JewelryResponse.class);
        assertThat(jewelryRepository.existsByArticle("R-585-7771")).isTrue();

        // 2. Поиск через JewelrySpecifications
        mockMvc.perform(get(BASE_URL)
                        .with(adminUser())
                        .param("categoryId", savedCategory.getId().toString())
                        .param("metal", "GOLD")
                        .param("hallmark", "585"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].article").value("R-585-7771"));

        // 3. Обновление изделия
        JewelryRequest updateRequest = new JewelryRequest(
                "R-585-7771",
                "Кольцо Золотое Сияние (Обновленное)",
                savedCategory.getId(),
                MetalType.GOLD,
                585,
                new BigDecimal("3.10"),
                new BigDecimal("17.5"),
                "бриллиант",
                new BigDecimal("52900.00"),
                4);

        mockMvc.perform(put(BASE_URL + "/{id}", created.id())
                        .with(adminUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Кольцо Золотое Сияние (Обновленное)"))
                .andExpect(jsonPath("$.price").value(52900.00));

        // 4. Загрузка фото
        MockMultipartFile photo = new MockMultipartFile(
                "file", "ring.png", MediaType.IMAGE_PNG_VALUE, "img".getBytes());
        when(storageService.store(eq("jewelry-photos"), any())).thenReturn("/jewelry-photos/ring.png");

        mockMvc.perform(multipart(BASE_URL + "/{id}/photo", created.id())
                        .file(photo)
                        .with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(content().string("/jewelry-photos/ring.png"));

        Jewelry inDb = jewelryRepository.findById(created.id()).orElseThrow();
        assertThat(inDb.getPhotoUrl()).isEqualTo("/jewelry-photos/ring.png");

        // 5. Снятие с продажи (мягкое удаление)
        mockMvc.perform(delete(BASE_URL + "/{id}", created.id())
                        .with(adminUser()))
                .andExpect(status().isNoContent());

        Jewelry discontinued = jewelryRepository.findById(created.id()).orElseThrow();
        assertThat(discontinued.getStatus()).isEqualTo(JewelryStatus.DISCONTINUED);
    }

    @Test
    @DisplayName("Кэширование: findById должен кэшироваться и сбрасываться при обновлении")
    void caching_ShouldCacheFindByIdAndEvictOnUpdate() throws Exception {
        Jewelry saved = jewelryRepository.save(Jewelry.builder()
                .article("R-925-8881")
                .name("Серебряное кольцо")
                .category(savedCategory)
                .metal(MetalType.SILVER)
                .hallmark(925)
                .weightGrams(new BigDecimal("2.10"))
                .price(new BigDecimal("2500.00"))
                .stockQuantity(7)
                .status(JewelryStatus.AVAILABLE)
                .build());

        mockMvc.perform(get(BASE_URL + "/{id}", saved.getId()).with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Серебряное кольцо"));

        assertThat(cacheManager.getCache("jewelry")).isNotNull();
        assertThat(cacheManager.getCache("jewelry").get(saved.getId())).isNotNull();

        JewelryRequest updateRequest = new JewelryRequest(
                "R-925-8881",
                "Серебряное кольцо (Люкс)",
                savedCategory.getId(),
                MetalType.SILVER,
                925,
                new BigDecimal("2.10"),
                null,
                null,
                new BigDecimal("3100.00"),
                7);

        mockMvc.perform(put(BASE_URL + "/{id}", saved.getId())
                        .with(adminUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk());

        assertThat(cacheManager.getCache("jewelry").get(saved.getId())).isNull();

        mockMvc.perform(get(BASE_URL + "/{id}", saved.getId()).with(adminUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Серебряное кольцо (Люкс)"));
    }
}
