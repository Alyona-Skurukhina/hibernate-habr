package ru.habr.hibernate.service;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.entity.Category;
import ru.habr.hibernate.entity.Comment;
import ru.habr.hibernate.entity.Info;
import ru.habr.hibernate.entity.Publication;
import ru.habr.hibernate.mapper.AuthorMapper;
import ru.habr.hibernate.mapper.CategoryMapper;
import ru.habr.hibernate.mapper.CommentMapper;
import ru.habr.hibernate.mapper.PublicationMapper;
import ru.habr.hibernate.repository.AuthorRepository;
import ru.habr.hibernate.repository.CategoryRepository;
import ru.habr.hibernate.repository.PublicationRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HabrSyncServiceTest {

    @Mock private SessionFactory sessionFactory;
    @Mock private Session session;
    @Mock private Transaction transaction;

    @Mock private AuthorRepository authorRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private PublicationRepository publicationRepository;

    @Spy private AuthorMapper authorMapper = new AuthorMapper();
    @Spy private CategoryMapper categoryMapper = new CategoryMapper();
    @Spy private CommentMapper commentMapper = new CommentMapper();
    @Spy private PublicationMapper publicationMapper = new PublicationMapper();

    private HabrSyncService syncService;

    @BeforeEach
    void setUp() {
        lenient().when(sessionFactory.getCurrentSession()).thenReturn(session);
        lenient().when(session.beginTransaction()).thenReturn(transaction);

        AuthorService authorService = new AuthorService(authorRepository, authorMapper);
        CategoryService categoryService = new CategoryService(categoryRepository, categoryMapper);
        CommentService commentService = new CommentService(authorService, commentMapper);

        syncService = new HabrSyncService(
                sessionFactory,
                authorService,
                categoryService,
                commentService,
                publicationRepository,
                publicationMapper
        );
    }

    private ParsedPublicationDto sampleDto(String url, String title, int views) {
        return new ParsedPublicationDto(
                title,
                LocalDateTime.now(),
                5,
                views,
                "Превью",
                "https://example.com",
                url,
                new ParsedPublicationDto.ParsedAuthorDto("ivan_dev", "Иван", BigDecimal.TEN, 50),
                List.of(new ParsedPublicationDto.ParsedCategoryDto("java", "Java")),
                List.of(new ParsedPublicationDto.ParsedCommentDto(
                        "Супер!",
                        LocalDateTime.now(),
                        new ParsedPublicationDto.ParsedAuthorDto("commenter", "Петр", BigDecimal.ONE, 5)
                ))
        );
    }

    @Test
    void saveOrUpdateArticles_shouldSaveNewEntitiesAndCommitTransaction() {
        ParsedPublicationDto dto = sampleDto("https://habr.com", "Новая статья", 120);

        when(authorRepository.findByNickname("ivan_dev")).thenReturn(Optional.empty());
        when(authorRepository.findByNickname("commenter")).thenReturn(Optional.empty());
        when(authorRepository.save(any(Author.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryRepository.findBySlug("java")).thenReturn(Optional.empty());
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.empty());

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(publicationRepository, times(1)).save(any(Publication.class));
        verify(transaction, times(1)).commit();
        verify(transaction, never()).rollback();
    }

    @Test
    void saveOrUpdateArticles_shouldUpdateExistingArticleWithoutCreatingDuplicates() {
        ParsedPublicationDto dto = sampleDto("https://habr.com", "Обновленная статья", 999);

        Author existingAuthor = new Author();
        existingAuthor.setId(10L);
        existingAuthor.setNickname("ivan_dev");

        Category existingCategory = new Category();
        existingCategory.setId(20L);
        existingCategory.setSlug("java");

        Publication existingPub = new Publication();
        existingPub.setId(30L);
        existingPub.setTitle("Старая статья");
        existingPub.setViewsCount(100);
        Info info = new Info();
        info.setFullTextUrl(dto.fullTextUrl());
        existingPub.setInfo(info);

        when(authorRepository.findByNickname("ivan_dev")).thenReturn(Optional.of(existingAuthor));
        when(authorRepository.findByNickname("commenter")).thenReturn(Optional.of(existingAuthor));
        when(categoryRepository.findBySlug("java")).thenReturn(Optional.of(existingCategory));
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.of(existingPub));

        syncService.saveOrUpdateArticles(List.of(dto));

        verify(publicationRepository, never()).save(any(Publication.class));
        verify(authorRepository, never()).save(any(Author.class));
        verify(categoryRepository, never()).save(any(Category.class));
        assertEquals(30L, existingPub.getId());
        assertEquals("Обновленная статья", existingPub.getTitle());
        assertEquals(999, existingPub.getViewsCount());
        verify(transaction, times(1)).commit();
    }

    @Test
    void saveOrUpdateArticles_shouldRollbackTransactionOnException() {
        ParsedPublicationDto dto = sampleDto("https://habr.com", "Статья с ошибкой", 10);

        when(authorRepository.findByNickname("ivan_dev")).thenReturn(Optional.empty());
        when(authorRepository.save(any(Author.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryRepository.findBySlug("java")).thenReturn(Optional.empty());
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.empty());
        when(transaction.isActive()).thenReturn(true);

        doThrow(new RuntimeException("DB connection error")).when(publicationRepository).save(any(Publication.class));

        assertDoesNotThrow(() -> syncService.saveOrUpdateArticles(List.of(dto)));

        verify(transaction, times(1)).rollback();
        verify(transaction, never()).commit();
    }

    @Test
    void saveOrUpdateArticles_shouldIgnoreNullOrEmptyList() {
        syncService.saveOrUpdateArticles(null);
        syncService.saveOrUpdateArticles(List.of());

        verifyNoInteractions(sessionFactory, publicationRepository);
    }
}
