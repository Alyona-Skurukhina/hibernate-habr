package ru.habr.hibernate.integration;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import ru.habr.hibernate.repository.CommentRepository;
import ru.habr.hibernate.repository.PublicationRepository;
import ru.habr.hibernate.service.AuthorService;
import ru.habr.hibernate.service.CategoryService;
import ru.habr.hibernate.service.CommentService;
import ru.habr.hibernate.service.HabrSyncService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HabrSyncIntegrationTest {

    private static SessionFactory sessionFactory;
    private AuthorRepository authorRepository;
    private CategoryRepository categoryRepository;
    private PublicationRepository publicationRepository;
    private CommentRepository commentRepository;
    private HabrSyncService syncService;

    @BeforeAll
    static void initFactory() {
        Configuration cfg = new Configuration();
        cfg.setProperty("hibernate.connection.driver_class", "org.h2.Driver");
        cfg.setProperty("hibernate.connection.url", "jdbc:h2:mem:habr_test_db;DB_CLOSE_DELAY=-1");
        cfg.setProperty("hibernate.connection.username", "sa");
        cfg.setProperty("hibernate.connection.password", "");
        cfg.setProperty("hibernate.current_session_context_class", "thread");
        cfg.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        cfg.setProperty("hibernate.show_sql", "false");

        cfg.addAnnotatedClass(Publication.class);
        cfg.addAnnotatedClass(Info.class);
        cfg.addAnnotatedClass(Category.class);
        cfg.addAnnotatedClass(Author.class);
        cfg.addAnnotatedClass(Comment.class);

        sessionFactory = cfg.buildSessionFactory();
    }


    @AfterAll
    static void closeFactory() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
    }

    @BeforeEach
    void setUp() {
        try (Session session = sessionFactory.openSession()) {
            Transaction tx = session.beginTransaction();
            session.createMutationQuery("DELETE FROM Comment").executeUpdate();
            session.createMutationQuery("DELETE FROM Info").executeUpdate();
            session.createNativeMutationQuery("DELETE FROM publication_categories").executeUpdate();
            session.createMutationQuery("DELETE FROM Publication").executeUpdate();
            session.createMutationQuery("DELETE FROM Category").executeUpdate();
            session.createMutationQuery("DELETE FROM Author").executeUpdate();
            tx.commit();
        }

        authorRepository = new AuthorRepository(sessionFactory);
        categoryRepository = new CategoryRepository(sessionFactory);
        publicationRepository = new PublicationRepository(sessionFactory);
        commentRepository = new CommentRepository(sessionFactory);

        AuthorService authorService = new AuthorService(authorRepository, new AuthorMapper());
        CategoryService categoryService = new CategoryService(categoryRepository, new CategoryMapper());
        CommentService commentService = new CommentService(authorService, new CommentMapper());

        syncService = new HabrSyncService(
                sessionFactory,
                authorService,
                categoryService,
                commentService,
                publicationRepository,
                new PublicationMapper()
        );
    }

    @Test
    void insert_shouldSaveArticlesWithoutDuplicatingSharedAuthorsAndCategories() {
        // при сохранении нескольких статей с общим автором и общей категорией в базу данных не записываются дубликаты
        ParsedPublicationDto.ParsedAuthorDto sharedAuthor =
                new ParsedPublicationDto.ParsedAuthorDto("shared_dev", "Алексей", new BigDecimal("88.00"), 500);
        ParsedPublicationDto.ParsedCategoryDto sharedCat =
                new ParsedPublicationDto.ParsedCategoryDto("java", "Java");
        ParsedPublicationDto.ParsedCategoryDto secondCat =
                new ParsedPublicationDto.ParsedCategoryDto("spring", "Spring");

        ParsedPublicationDto article1 = new ParsedPublicationDto(
                "Статья 1",
                LocalDateTime.now(),
                5,
                100,
                "Превью 1",
                "https://img.com",
                "https://habr.com/ru/articles/1125872/",
                sharedAuthor,
                List.of(sharedCat),
                List.of(new ParsedPublicationDto.ParsedCommentDto("Первый коммент", LocalDateTime.now(), sharedAuthor))
        );

        ParsedPublicationDto article2 = new ParsedPublicationDto(
                "Статья 2",
                LocalDateTime.now(),
                7,
                200,
                "Превью 2",
                "https://img.com",
                "https://habr.com/ru/companies/otus/articles/1119640/",
                sharedAuthor,
                List.of(sharedCat, secondCat),
                List.of()
        );

        syncService.saveOrUpdateArticles(List.of(article1, article2));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        List<Publication> pubs = publicationRepository.findAllWithDetails();
        List<Author> authors = authorRepository.findAll();
        boolean hasJava = categoryRepository.findBySlug("java").isPresent();
        boolean hasSpring = categoryRepository.findBySlug("spring").isPresent();
        List<Comment> comments = commentRepository.findAll();
        tx.commit();

        assertEquals(2, pubs.size());
        assertEquals(1, authors.size(), "Общий автор не должен дублироваться");
        assertTrue(hasJava && hasSpring, "Обе категории ('java' и 'spring') должны быть сохранены без дубликатов");
        assertEquals(1, comments.size());
    }

    @Test
    void updateIdempotency_shouldUpdateViewsAndDetailsOnRepeatedSync() {
        // проверяет идемпотентность и обновление данных в реальной базе H2 при повторной синхронизации уже существующей статьи
        String url = "https://habr.com";
        ParsedPublicationDto.ParsedAuthorDto author =
                new ParsedPublicationDto.ParsedAuthorDto("author1", "Имя 1", new BigDecimal("10.00"), 10);

        ParsedPublicationDto initial = new ParsedPublicationDto(
                "Начальный заголовок",
                LocalDateTime.now(),
                4,
                150,
                "Старое превью",
                "https://img.com",
                url,
                author,
                List.of(new ParsedPublicationDto.ParsedCategoryDto("devops", "DevOps")),
                List.of()
        );

        syncService.saveOrUpdateArticles(List.of(initial));

        ParsedPublicationDto.ParsedAuthorDto updatedAuthor =
                new ParsedPublicationDto.ParsedAuthorDto("author1", "Имя 1", new BigDecimal("25.50"), 45);
        ParsedPublicationDto updated = new ParsedPublicationDto(
                "Обновленный заголовок",
                LocalDateTime.now(),
                6,
                1850,
                "Новое превью",
                "https://img.com",
                url,
                updatedAuthor,
                List.of(new ParsedPublicationDto.ParsedCategoryDto("devops", "DevOps")),
                List.of()
        );

        syncService.saveOrUpdateArticles(List.of(updated));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        List<Publication> pubs = publicationRepository.findAllWithDetails();
        Author savedAuthor = authorRepository.findByNickname("author1").orElseThrow();
        tx.commit();

        assertEquals(1, pubs.size(), "При повторной синхронизации не должно создаваться дублей статей");
        Publication pub = pubs.get(0);
        assertEquals("Обновленный заголовок", pub.getTitle());
        assertEquals(1850, pub.getViewsCount());
        assertEquals(6, pub.getReadingTime());
        assertEquals("https://img.com", pub.getInfo().getImageUrl());
        assertEquals(new BigDecimal("25.50"), savedAuthor.getRating());
        assertEquals(45, savedAuthor.getFollowersCount());
    }

    @Test
    void rollback_shouldLeaveNoOrphanRecordsWhenInvalidDataProvided() {
        // Проверяет откат транзакции (Rollback) в реальной базе H2

        // Передаем title = null (в БД колонка nullable = false), что вызовет ConstraintViolationException при commit
        ParsedPublicationDto invalidDto = new ParsedPublicationDto(
                null,
                LocalDateTime.now(),
                5,
                100,
                "Превью",
                "https://img.com",
                "https://habr.com",
                new ParsedPublicationDto.ParsedAuthorDto("orphan_author", "Осиротевший Автор", BigDecimal.ONE, 1),
                List.of(new ParsedPublicationDto.ParsedCategoryDto("orphan_cat", "Осиротевшая Категория")),
                List.of()
        );

        syncService.saveOrUpdateArticles(List.of(invalidDto));

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        assertTrue(publicationRepository.findAll().isEmpty());
        assertTrue(authorRepository.findAll().isEmpty(), "В таблице authors не должно остаться осиротевших записей");
        assertTrue(categoryRepository.findAll().isEmpty(), "В таблице categories не должно остаться осиротевших записей");
        tx.commit();
    }

    @Test
    void equalsAndHashCode_publicationShouldNotBeLostInHashSetBeforeAndAfterSave() {
        // проверяет корректность работы equals() и hashCode() в сущности Publication при работе с HashSet до и после сохранения в базу данных
        Publication pub = new Publication();
        pub.setTitle("HashSet Test Article");
        pub.setPublishedAt(LocalDateTime.now());
        pub.setReadingTime(3);
        pub.setViewsCount(50);

        Info info = new Info();
        info.setFullTextUrl("https://habr.com");
        pub.setInfo(info);

        Author author = new Author();
        author.setNickname("hash_author");
        author.setName("Hash Author");
        author.addPublication(pub);

        Set<Publication> set = new HashSet<>();
        set.add(pub);

        assertNull(pub.getId());
        assertTrue(set.contains(pub), "Сущность должна находиться в HashSet до сохранения (id == null)");

        Session session = sessionFactory.getCurrentSession();
        Transaction tx = session.beginTransaction();
        authorRepository.save(author);
        publicationRepository.save(pub);
        tx.commit();

        assertNotNull(pub.getId(), "После сохранения база должна присвоить id");
        assertTrue(set.contains(pub), "Сущность не должна теряться в HashSet после присвоения id");
    }
}
