package ru.habr.hibernate.service;

import lombok.extern.slf4j.Slf4j;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Category;
import ru.habr.hibernate.mapper.CategoryMapper;
import ru.habr.hibernate.repository.CategoryRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(CategoryRepository categoryRepository, CategoryMapper categoryMapper) {
        this.categoryRepository = categoryRepository;
        this.categoryMapper = categoryMapper;
    }

    public Set<Category> findOrCreateCategories(List<ParsedPublicationDto.ParsedCategoryDto> categoryDtos) {
        Set<Category> categories = new HashSet<>();
        if (categoryDtos == null) {
            return categories;
        }
        for (ParsedPublicationDto.ParsedCategoryDto catDto : categoryDtos) {
            if (catDto == null) {
                continue;
            }
            Category category = categoryRepository.findBySlug(catDto.slug())
                    .map(existingCat -> {
                        categoryMapper.updateCategoryEntity(existingCat, catDto);
                        return existingCat;
                    })
                    .orElseGet(() -> {
                        Category newCat = categoryMapper.toCategoryEntity(catDto);
                        Category savedCat = categoryRepository.save(newCat);
                        log.info("Создана новая категория: {} ({})", savedCat.getTitle(), savedCat.getSlug());
                        return savedCat;
                    });
            categories.add(category);
        }
        return categories;
    }
}
