package ru.habr.hibernate.mapper;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.entity.Category;
import ru.habr.hibernate.entity.Info;
import ru.habr.hibernate.entity.Publication;

import java.util.Set;

public class PublicationMapper {

    public Publication toPublicationEntity(ParsedPublicationDto dto, Author author, Set<Category> categories) {
        if (dto == null) return null;
        Publication publication = new Publication();
        Info info = new Info();
        info.setFullTextUrl(dto.fullTextUrl());
        info.setImageUrl(dto.imageUrl());
        publication.setInfo(info);
        publication.setPreviewText(dto.previewText());
        publication.setTitle(dto.title());
        publication.setPublishedAt(dto.publishedAt());
        publication.setReadingTime(dto.readingTime());
        publication.setViewsCount(dto.viewsCount());

        if (author != null) {
            author.addPublication(publication);
        }
        if (categories != null) {
            for (Category category : categories) {
                publication.addCategory(category);
            }
        }
        return publication;
    }

    public void updatePublicationEntity(Publication target, ParsedPublicationDto dto, Author author, Set<Category> categories) {
        if (target == null || dto == null) {return;}
        target.setTitle(dto.title());
        target.setReadingTime(dto.readingTime());
        target.setPreviewText(dto.previewText());
        target.setViewsCount(dto.viewsCount());
        if (target.getInfo() != null) {
            target.getInfo().setImageUrl(dto.imageUrl());
        }
    }
}
