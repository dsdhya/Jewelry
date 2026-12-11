package ru.university.jewelry.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import ru.university.jewelry.dto.CategoryResponse;
import ru.university.jewelry.dto.JewelryFilter;
import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.JewelryResponse;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Category;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.repository.JewelryRepository;
import ru.university.jewelry.storage.StorageService;

@ExtendWith(MockitoExtension.class)
public class JewelryServiceTest {

    @Mock
    private JewelryRepository repository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private StorageService storageService;

    @Mock
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private JewelryService service;

    private Category category;
    private CategoryResponse categoryResponse;
    private Jewelry jewelry;
    private JewelryRequest request;

    @BeforeEach
    void setUp() {
        category = Category.builder()
                .id(1L)
                .name("Кольца")
                .build();
        categoryResponse = new CategoryResponse(1L, "Кольца", null);

        jewelry = Jewelry.builder()
                .id(10L)
                .article("R-585-0001")
                .name("Кольцо с бриллиантом")
                .category(category)
                .metal(MetalType.GOLD)
                .hallmark(585)
                .weightGrams(new BigDecimal("2.50"))
                .size(new BigDecimal("17.0"))
                .stone("бриллиант")
                .price(new BigDecimal("54990.00"))
                .stockQuantity(3)
                .status(JewelryStatus.AVAILABLE)
                .build();

        request = new JewelryRequest(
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
    }

    @Test
    @DisplayName("findAll: должен возвращать страницу с отфильтрованными изделиями")
    void findAll_ShouldReturnPageOfJewelryResponse() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Jewelry> jewelryPage = new PageImpl<>(List.of(jewelry), pageable, 1);
        JewelryFilter filter = new JewelryFilter(1L, MetalType.GOLD, 585, null, null, null, null);

        when(repository.findAll(ArgumentMatchers.<Specification<Jewelry>>any(), eq(pageable)))
                .thenReturn(jewelryPage);
        when(categoryService.toResponse(category)).thenReturn(categoryResponse);

        Page<JewelryResponse> result = service.findAll(filter, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        JewelryResponse response = result.getContent().get(0);
        assertEquals(jewelry.getId(), response.id());
        assertEquals(jewelry.getArticle(), response.article());
        assertEquals(jewelry.getName(), response.name());
        assertEquals(jewelry.getPrice(), response.price());
        assertEquals(jewelry.getStatus(), response.status());
        assertEquals("Кольца", response.category().name());

        verify(repository).findAll(ArgumentMatchers.<Specification<Jewelry>>any(), eq(pageable));
    }

    @Test
    @DisplayName("findById: должен возвращать DTO изделия, если оно найдено")
    void findById_WhenExists_ShouldReturnJewelryResponse() {
        when(repository.findById(10L)).thenReturn(Optional.of(jewelry));
        when(categoryService.toResponse(category)).thenReturn(categoryResponse);

        JewelryResponse result = service.findById(10L);

        assertNotNull(result);
        assertEquals(10L, result.id());
        assertEquals("Кольцо с бриллиантом", result.name());
        assertEquals("Кольца", result.category().name());
        verify(repository).findById(10L);
    }

    @Test
    @DisplayName("findById: должен выбрасывать NotFoundException, если изделие не найдено")
    void findById_WhenNotExists_ShouldThrowNotFoundException() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        NotFoundException exception = assertThrows(NotFoundException.class, () -> service.findById(99L));
        assertEquals("Изделие с id=99 не найдено", exception.getMessage());
        verify(repository).findById(99L);
    }

    @Test
    @DisplayName("create: должен создавать и сохранять изделие при валидных данных")
    void create_WhenValid_ShouldSaveAndReturnResponse() {
        when(repository.existsByArticle(request.article())).thenReturn(false);
        when(categoryService.getEntity(1L)).thenReturn(category);
        when(repository.save(any(Jewelry.class))).thenReturn(jewelry);
        when(categoryService.toResponse(category)).thenReturn(categoryResponse);

        JewelryResponse result = service.create(request);

        assertNotNull(result);
        assertEquals(jewelry.getId(), result.id());
        assertEquals(request.name(), result.name());
        assertEquals("Кольца", result.category().name());

        ArgumentCaptor<Jewelry> captor = ArgumentCaptor.forClass(Jewelry.class);
        verify(repository).save(captor.capture());

        Jewelry saved = captor.getValue();
        assertEquals(request.article(), saved.getArticle());
        assertEquals(request.name(), saved.getName());
        assertEquals(category, saved.getCategory());
        assertEquals(request.metal(), saved.getMetal());
        assertEquals(request.hallmark(), saved.getHallmark());
        assertEquals(JewelryStatus.AVAILABLE, saved.getStatus());
    }

    @Test
    @DisplayName("create: должен выбрасывать BusinessException, если артикул уже существует")
    void create_WhenArticleExists_ShouldThrowBusinessException() {
        when(repository.existsByArticle(request.article())).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.create(request));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("create: должен выбрасывать BusinessException, если проба недопустима для металла")
    void create_WhenHallmarkInvalid_ShouldThrowBusinessException() {
        JewelryRequest invalidHallmarkRequest = new JewelryRequest(
                "R-999-0001",
                "Кольцо",
                1L,
                MetalType.SILVER,
                585,
                new BigDecimal("2.00"),
                new BigDecimal("17.0"),
                null,
                new BigDecimal("3000.00"),
                2);
        when(repository.existsByArticle(invalidHallmarkRequest.article())).thenReturn(false);

        assertThrows(BusinessException.class, () -> service.create(invalidHallmarkRequest));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("update: должен обновлять поля изделия, если оно найдено")
    void update_WhenExists_ShouldUpdateAndReturnResponse() {
        JewelryRequest updateRequest = new JewelryRequest(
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

        when(repository.findById(10L)).thenReturn(Optional.of(jewelry));
        when(categoryService.getEntity(1L)).thenReturn(category);
        when(repository.save(any(Jewelry.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(categoryService.toResponse(category)).thenReturn(categoryResponse);

        JewelryResponse result = service.update(updateRequest, 10L);

        assertNotNull(result);
        assertEquals(10L, result.id());
        assertEquals("Обновленное кольцо", result.name());
        assertEquals(new BigDecimal("65000.00"), result.price());
        verify(repository).save(jewelry);
    }

    @Test
    @DisplayName("update: должен выбрасывать NotFoundException, если изделие не найдено")
    void update_WhenNotExists_ShouldThrowNotFoundException() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.update(request, 99L));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("delete: должен переводить изделие в статус DISCONTINUED")
    void delete_WhenExists_ShouldMarkDiscontinued() {
        when(repository.findById(10L)).thenReturn(Optional.of(jewelry));

        service.delete(10L);

        assertEquals(JewelryStatus.DISCONTINUED, jewelry.getStatus());
        verify(repository).save(jewelry);
    }

    @Test
    @DisplayName("delete: должен выбрасывать NotFoundException, если изделие не найдено")
    void delete_WhenNotExists_ShouldThrowNotFoundException() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.delete(99L));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("uploadPhoto: должен сохранять файл в StorageService и обновлять photoUrl")
    void uploadPhoto_WhenExists_ShouldStorePhotoAndUpdateUrl() {
        MultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", "image-bytes".getBytes());
        String expectedUrl = "/jewelry-photos/test.jpg";

        when(repository.findById(10L)).thenReturn(Optional.of(jewelry));
        when(storageService.store("jewelry-photos", file)).thenReturn(expectedUrl);

        String actualUrl = service.uploadPhoto(10L, file);

        assertEquals(expectedUrl, actualUrl);
        assertEquals(expectedUrl, jewelry.getPhotoUrl());
        verify(storageService).store("jewelry-photos", file);
    }

    @Test
    @DisplayName("uploadPhoto: должен выбрасывать NotFoundException, если изделие не найдено")
    void uploadPhoto_WhenNotExists_ShouldThrowNotFoundException() {
        MultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", "image-bytes".getBytes());
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.uploadPhoto(99L, file));
        verify(storageService, never()).store(any(), any());
    }

    @Test
    @DisplayName("deletePhoto: должен удалять старый файл и обнулять photoUrl")
    void deletePhoto_WhenExists_ShouldDeleteFileAndClearUrl() {
        jewelry.setPhotoUrl("/jewelry-photos/old.jpg");
        when(repository.findById(10L)).thenReturn(Optional.of(jewelry));

        service.deletePhoto(10L);

        verify(storageService).delete("/jewelry-photos/old.jpg");
        verify(repository).save(jewelry);
        assertEquals(null, jewelry.getPhotoUrl());
    }
}
