package ru.habr.hibernate.mapper;

import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Category;

public class CategoryMapper {

    public Category toCategoryEntity(ParsedPublicationDto.ParsedCategoryDto dto) {
        if (dto == null) return null;
        Category category = new Category();
        category.setSlug(dto.slug());
        category.setTitle(dto.title());
        return category;
    }

    public void updateCategoryEntity(Category target, ParsedPublicationDto.ParsedCategoryDto dto){
        if (target == null || dto == null) {return;}
        target.setTitle(dto.title());
    }
}
