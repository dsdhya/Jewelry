package ru.university.jewelry.service;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.CategoryRequest;
import ru.university.jewelry.dto.CategoryResponse;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Category;
import ru.university.jewelry.repository.CategoryRepository;
import ru.university.jewelry.repository.JewelryRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository repository;
    private final JewelryRepository jewelryRepository;

    @Cacheable("categories")
    public List<CategoryResponse> findAll() {
        log.debug("Загрузка списка категорий из БД");
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    public CategoryResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @CacheEvict(value = "categories", allEntries = true)
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (repository.existsByName(request.name())) {
            throw new BusinessException("Категория «" + request.name() + "» уже существует");
        }
        Category saved = repository.save(Category.builder()
                .name(request.name())
                .description(request.description())
                .build());
        log.info("Создана категория id={} «{}»", saved.getId(), saved.getName());
        return toResponse(saved);
    }

    // при переименовании категории сбрасываем и кэш изделий: в карточках хранится название категории
    @Caching(evict = {
            @CacheEvict(value = "categories", allEntries = true),
            @CacheEvict(value = "jewelry", allEntries = true) })
    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getEntity(id);
        if (repository.existsByNameAndIdNot(request.name(), id)) {
            throw new BusinessException("Категория «" + request.name() + "» уже существует");
        }
        category.setName(request.name());
        category.setDescription(request.description());
        log.info("Категория id={} обновлена: «{}»", id, request.name());
        return toResponse(repository.save(category));
    }

    @Caching(evict = {
            @CacheEvict(value = "categories", allEntries = true),
            @CacheEvict(value = "jewelry", allEntries = true) })
    @Transactional
    public void delete(Long id) {
        Category category = getEntity(id);
        if (jewelryRepository.existsByCategoryId(id)) {
            throw new BusinessException("Нельзя удалить категорию «" + category.getName() + "»: в ней есть изделия");
        }
        repository.delete(category);
        log.info("Категория id={} «{}» удалена", id, category.getName());
    }

    public Category getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Категория с id=" + id + " не найдена"));
    }

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription());
    }
}
