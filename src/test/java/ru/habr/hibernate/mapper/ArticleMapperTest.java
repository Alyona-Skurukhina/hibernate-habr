package ru.habr.hibernate.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.entity.Category;
import ru.habr.hibernate.entity.Comment;
import ru.habr.hibernate.entity.Info;
import ru.habr.hibernate.entity.Publication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ArticleMapperTest {

    private PublicationMapper publicationMapper;
    private AuthorMapper authorMapper;
    private CategoryMapper categoryMapper;
    private CommentMapper commentMapper;

    @BeforeEach
    void setUp() {
        publicationMapper = new PublicationMapper();
        authorMapper = new AuthorMapper();
        categoryMapper = new CategoryMapper();
        commentMapper = new CommentMapper();
    }

    @Test
    void toPublicationEntity_shouldCreateEntityWithBidirectionalRelations() {
        // Arrange: готовим изолированные входные данные
        LocalDateTime publishedAt = LocalDateTime.of(2026, 5, 10, 12, 0);
        ParsedPublicationDto dto = new ParsedPublicationDto(
                "Новая статья",
                publishedAt,
                8,
                500,
                "Текст превью",
                "https://" + "example.com",
                "https://" + "habr.com",
                null,
                List.of(),
                List.of()
        );

        Author author = new Author();
        author.setNickname("dev1");
        author.setName("Иван");

        Category category = new Category();
        category.setSlug("java");
        category.setTitle("Java");

        // Act: вызываем только тестируемый маппер
        Publication publication = publicationMapper.toPublicationEntity(dto, author, Set.of(category));

        // Assert: проверяем все поля и двусторонние связи единым блоком
        assertNotNull(publication);
        assertAll("Проверка полей Publication и двусторонних связей",
                () -> assertEquals("Новая статья", publication.getTitle()),
                () -> assertEquals(publishedAt, publication.getPublishedAt()),
                () -> assertEquals(8, publication.getReadingTime()),
                () -> assertEquals(500, publication.getViewsCount()),
                () -> assertEquals("Текст превью", publication.getPreviewText()),

                // Связь 1:1 Publication <-> Info
                () -> assertNotNull(publication.getInfo()),
                () -> assertEquals("https://habr.com", publication.getInfo().getFullTextUrl()),
                () -> assertEquals("https://example.com", publication.getInfo().getImageUrl()),
                () -> assertSame(publication, publication.getInfo().getPublication()),

                // Связь M:1 Publication <-> Author
                () -> assertSame(author, publication.getAuthor()),
                () -> assertTrue(author.getPublications().contains(publication)),

                // Связь M:N Publication <-> Category
                () -> assertTrue(publication.getCategories().contains(category)),
                () -> assertTrue(category.getPublications().contains(publication))
        );
    }


    @Test
    void updatePublicationEntity_shouldUpdateFieldsWithoutLosingPrimaryKey() {
        //  обновление уже существующей в базе статьи новыми данными с сайта без потери её первичных ключей
        Publication existing = new Publication();
        existing.setId(42L);
        existing.setTitle("Старый заголовок");
        existing.setReadingTime(3);
        existing.setViewsCount(100);
        existing.setPreviewText("Старое превью");

        Info info = new Info();
        info.setId(99L);
        info.setFullTextUrl("https://habr.com");
        info.setImageUrl("https://example.com");
        existing.setInfo(info);

        ParsedPublicationDto updateDto = new ParsedPublicationDto(
                "Обновленный заголовок",
                LocalDateTime.now(),
                12,
                2500,
                "Обновленное превью",
                "https://example.com",
                "https://habr.com",
                null,
                List.of(),
                List.of()
        );

        publicationMapper.updatePublicationEntity(existing, updateDto, null, Set.of());

        assertAll("Обновление полей с сохранением первичных ключей",
                () -> assertEquals(42L, existing.getId()),
                () -> assertEquals(99L, existing.getInfo().getId()),
                () -> assertEquals("Обновленный заголовок", existing.getTitle()),
                () -> assertEquals(12, existing.getReadingTime()),
                () -> assertEquals(2500, existing.getViewsCount()),
                () -> assertEquals("Обновленное превью", existing.getPreviewText()),
                () -> assertEquals("https://example.com", existing.getInfo().getImageUrl()),
                () -> assertEquals("https://habr.com", existing.getInfo().getFullTextUrl())
        );
    }

    @Test
    void mappers_shouldReturnNullWhenDtoIsNull() {
        // проверяет защиту всех 4 мапперов от пустых входных данных
        assertAll(
                () -> assertNull(publicationMapper.toPublicationEntity(null, null, null)),
                () -> assertNull(authorMapper.toAuthorEntity(null)),
                () -> assertNull(categoryMapper.toCategoryEntity(null)),
                () -> assertNull(commentMapper.toCommentEntity(null, null))
        );
    }

    @Test
    void updateAuthorEntity_shouldUpdateFieldsWithoutLosingId() {
        Author author = new Author();
        author.setId(1L);
        author.setNickname("nick");

        authorMapper.updateAuthorEntity(
                author,
                new ParsedPublicationDto.ParsedAuthorDto("nick", "Новое Имя", new BigDecimal("55.00"), 300)
        );

        assertAll(
                () -> assertEquals(1L, author.getId()),
                () -> assertEquals("Новое Имя", author.getName()),
                () -> assertEquals(new BigDecimal("55.00"), author.getRating()),
                () -> assertEquals(300, author.getFollowersCount())
        );
    }

    @Test
    void updateCategoryEntity_shouldUpdateTitleWithoutLosingId() {
        // проверяет обновление отображаемого названия хаба/категории при сохранении её ключа id и системного имени slug
        Category category = new Category();
        category.setId(2L);
        category.setSlug("java");

        categoryMapper.updateCategoryEntity(
                category,
                new ParsedPublicationDto.ParsedCategoryDto("java", "Java SE")
        );

        assertAll(
                () -> assertEquals(2L, category.getId()),
                () -> assertEquals("Java SE", category.getTitle())
        );
    }

    @Test
    void toCommentEntity_shouldCreateCommentLinkedToAuthor() {
        // проверяет создание новой сущности комментария из DTO и её привязку к автору
        Author author = new Author();
        author.setNickname("commenter");
        LocalDateTime commentTime = LocalDateTime.of(2026, 5, 10, 15, 0);

        Comment comment = commentMapper.toCommentEntity(
                new ParsedPublicationDto.ParsedCommentDto("Комментарий", commentTime, null),
                author
        );

        assertAll(
                () -> assertEquals("Комментарий", comment.getText()),
                () -> assertEquals(commentTime, comment.getCreatedAt()),
                () -> assertSame(author, comment.getAuthor())
        );
    }
}
