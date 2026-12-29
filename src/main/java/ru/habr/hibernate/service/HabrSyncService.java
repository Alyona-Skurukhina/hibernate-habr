package ru.habr.hibernate.service;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.entity.Category;
import ru.habr.hibernate.entity.Comment;
import ru.habr.hibernate.entity.Publication;
import ru.habr.hibernate.mapper.CommentMapper;
import ru.habr.hibernate.mapper.PublicationMapper;
import ru.habr.hibernate.repository.PublicationRepository;

import java.util.List;
import java.util.Set;

@Slf4j
public class HabrSyncService {

    private final SessionFactory sessionFactory;
    private final AuthorService authorService;
    private final CategoryService categoryService;
    private final CommentService commentService;
    private final PublicationRepository publicationRepository;
    private final PublicationMapper publicationMapper;


    public HabrSyncService(SessionFactory sessionFactory, AuthorService authorService, CategoryService categoryService, CommentService commentService,
                           PublicationRepository publicationRepository, PublicationMapper publicationMapper) {
        this.sessionFactory = sessionFactory;
        this.authorService = authorService;
        this.categoryService = categoryService;
        this.publicationRepository = publicationRepository;
        this.publicationMapper = publicationMapper;
        this.commentService = commentService;
    }

    public void saveOrUpdateArticles(List<ParsedPublicationDto> articles) {
        if (articles == null || articles.isEmpty()) {
            log.warn("Передан пустой список публикаций для синхронизации");
            return;
        }
        log.info("Начало синхронизации {} публикаций", articles.size());
        for (ParsedPublicationDto dto : articles) {
            saveOrUpdateSingleArticle(dto);
        }
        log.info("Синхронизация публикаций завершена");
    }

    private void saveOrUpdateSingleArticle(ParsedPublicationDto dto) {
        if (dto == null) {
            return;
        }
        Session session = sessionFactory.getCurrentSession();
        Transaction transaction = session.beginTransaction();

        try {
            Author author = authorService.findOrCreateAuthor(dto.author());
            Set<Category> categories = categoryService.findOrCreateCategories(dto.categories());
            Set<Comment> comments = commentService.findOrCreateComments(dto.comments());

            publicationRepository.findByFullTextUrl(dto.fullTextUrl())
                    .ifPresentOrElse(
                            existingPub -> { publicationMapper.updatePublicationEntity(existingPub, dto, author, categories);
                                log.info("Обновлена существующая публикация: {}", dto.title());
                            },
                            () -> { Publication newPub = publicationMapper.toPublicationEntity(dto, author, categories);
                                if (comments != null) {
                                    for (Comment comment : comments) {
                                        newPub.addComment(comment);
                                    }
                                }
                                publicationRepository.save(newPub);
                                log.info("Сохранена новая публикация: {}", dto.title());
                            }
                    );

            transaction.commit();
        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) {
                transaction.rollback();
            }
            log.error("Ошибка при сохранении публикации '{}', транзакция отменена", dto.title(), e);
        }
    }
}
