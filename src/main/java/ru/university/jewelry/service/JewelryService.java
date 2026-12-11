package ru.university.jewelry.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.JewelryFilter;
import ru.university.jewelry.dto.JewelryRequest;
import ru.university.jewelry.dto.JewelryResponse;
import ru.university.jewelry.dto.LowStockEvent;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.repository.JewelryRepository;
import ru.university.jewelry.repository.spec.JewelrySpecifications;
import ru.university.jewelry.storage.StorageService;

@Slf4j
@Service
@RequiredArgsConstructor
public class JewelryService {

    private final JewelryRepository repository;
    private final CategoryService categoryService;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${app.stock.low-threshold:2}")
    private int lowStockThreshold;

    @Cacheable("jewelry")
    public Page<JewelryResponse> findAll(JewelryFilter filter, Pageable pageable) {
        log.debug("Поиск изделий в БД: фильтр {}, страница {}", filter, pageable);
        Integer lowStockMax = Boolean.TRUE.equals(filter.lowStock()) ? lowStockThreshold : null;
        return repository.findAll(JewelrySpecifications.withFilter(filter.categoryId(),
                filter.metal(), filter.hallmark(), filter.size(), filter.minPrice(), filter.maxPrice(), lowStockMax),
                pageable)
                .map(this::toResponse);
    }

    @Cacheable("jewelry")
    public JewelryResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @CacheEvict(value = "jewelry", allEntries = true)
    public JewelryResponse create(JewelryRequest request) {
        if (repository.existsByArticle(request.article())) {
            throw new BusinessException("Изделие с артикулом " + request.article() + " уже есть");
        }
        Jewelry jewelry = new Jewelry();
        fillFromRequest(jewelry, request);
        Jewelry saved = repository.save(jewelry);
        log.info("Создано изделие id={} арт.{} «{}»", saved.getId(), saved.getArticle(), saved.getName());
        return toResponse(saved);
    }

    @CacheEvict(value = "jewelry", allEntries = true)
    public JewelryResponse update(JewelryRequest request, Long id) {
        Jewelry jewelry = getEntity(id);
        if (!jewelry.getArticle().equals(request.article()) && repository.existsByArticle(request.article())) {
            throw new BusinessException("Изделие с артикулом " + request.article() + " уже есть");
        }
        fillFromRequest(jewelry, request);
        log.info("Изделие id={} обновлено: цена {}, остаток {}", id, request.price(), request.stockQuantity());
        return toResponse(repository.save(jewelry));
    }

    @CacheEvict(value = "jewelry", allEntries = true)
    public void delete(Long id) {
        Jewelry jewelry = getEntity(id);
        jewelry.setStatus(JewelryStatus.DISCONTINUED);
        repository.save(jewelry);
        log.info("Изделие id={} снято с продажи (DISCONTINUED)", id);
    }

    @Transactional
    @CacheEvict(value = "jewelry", allEntries = true)
    public String uploadPhoto(Long id, MultipartFile file) {
        Jewelry jewelry = getEntity(id);
        String oldUrl = jewelry.getPhotoUrl();
        String url = storageService.store("jewelry-photos", file);
        jewelry.setPhotoUrl(url);
        repository.save(jewelry);
        if (oldUrl != null && !oldUrl.isBlank()) {
            storageService.delete(oldUrl);
        }
        log.info("К изделию id={} загружено фото {}", id, url);
        return url;
    }

    @Transactional
    @CacheEvict(value = "jewelry", allEntries = true)
    public void deletePhoto(Long id) {
        Jewelry jewelry = getEntity(id);
        String oldUrl = jewelry.getPhotoUrl();
        if (oldUrl != null && !oldUrl.isBlank()) {
            storageService.delete(oldUrl);
        }
        jewelry.setPhotoUrl(null);
        repository.save(jewelry);
        log.info("У изделия id={} удалено фото", id);
    }

    public Jewelry getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Изделие с id=" + id + " не найдено"));
    }

    @CacheEvict(value = "jewelry", allEntries = true)
    @Transactional
    public void changeStock(Jewelry jewelry, int delta) {
        jewelry.setStockQuantity(jewelry.getStockQuantity() + delta);
        refreshStatus(jewelry);
        repository.save(jewelry);
        log.info("Остаток изделия id={} изменён на {}: теперь {} шт., статус {}",
                jewelry.getId(), delta, jewelry.getStockQuantity(), jewelry.getStatus());
        // списание опустило остаток до порога - предупреждаем (лог + SSE-событие low-stock)
        if (delta < 0 && jewelry.getStockQuantity() <= lowStockThreshold) {
            log.warn("Заканчивается изделие id={} арт.{}: осталось {} шт. (порог {})", jewelry.getId(),
                    jewelry.getArticle(), jewelry.getStockQuantity(), lowStockThreshold);
            eventPublisher.publishEvent(new LowStockEvent(jewelry.getId(), jewelry.getArticle(), jewelry.getName(),
                    jewelry.getStockQuantity(), lowStockThreshold));
        }
    }

    private void fillFromRequest(Jewelry jewelry, JewelryRequest request) {
        if (!request.metal().isValidHallmark(request.hallmark())) {
            throw new BusinessException("Проба " + request.hallmark() + " недопустима для металла "
                    + request.metal() + ". Допустимые: " + request.metal().getAllowedHallmarks());
        }
        jewelry.setArticle(request.article());
        jewelry.setName(request.name());
        jewelry.setCategory(categoryService.getEntity(request.categoryId()));
        jewelry.setMetal(request.metal());
        jewelry.setHallmark(request.hallmark());
        jewelry.setWeightGrams(request.weightGrams());
        jewelry.setSize(request.size());
        jewelry.setStone(request.stone());
        jewelry.setPrice(request.price());
        jewelry.setStockQuantity(request.stockQuantity());
        refreshStatus(jewelry);
    }

    private void refreshStatus(Jewelry jewelry) {
        if (jewelry.getStatus() == JewelryStatus.DISCONTINUED) {
            return;
        }
        jewelry.setStatus(jewelry.getStockQuantity() > 0 ? JewelryStatus.AVAILABLE : JewelryStatus.OUT_OF_STOCK);
    }

    private JewelryResponse toResponse(Jewelry jewelry) {
        return new JewelryResponse(
                jewelry.getId(),
                jewelry.getArticle(),
                jewelry.getName(),
                categoryService.toResponse(jewelry.getCategory()),
                jewelry.getMetal(),
                jewelry.getHallmark(),
                jewelry.getWeightGrams(),
                jewelry.getSize(),
                jewelry.getStone(),
                jewelry.getPrice(),
                jewelry.getStockQuantity(),
                jewelry.getStatus(),
                jewelry.getPhotoUrl());
    }
}
