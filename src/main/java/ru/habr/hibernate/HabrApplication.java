package ru.habr.hibernate;

import lombok.extern.slf4j.Slf4j;
import org.h2.tools.Server;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ru.habr.hibernate.mapper.AuthorMapper;
import ru.habr.hibernate.mapper.CategoryMapper;
import ru.habr.hibernate.mapper.CommentMapper;
import ru.habr.hibernate.mapper.PublicationMapper;
import ru.habr.hibernate.parser.HabrParser;
import ru.habr.hibernate.parser.JsoupHabrParser;
import ru.habr.hibernate.repository.AuthorRepository;
import ru.habr.hibernate.repository.CategoryRepository;
import ru.habr.hibernate.repository.PublicationRepository;
import ru.habr.hibernate.sheduler.HabrSyncScheduler;
import ru.habr.hibernate.service.AuthorService;
import ru.habr.hibernate.service.CategoryService;
import ru.habr.hibernate.service.CommentService;
import ru.habr.hibernate.service.HabrSyncService;

import java.util.concurrent.TimeUnit;

@Slf4j
public class HabrApplication {

    private static final int SYNC_INTERVAL_SECONDS = 60;
    private static final String H2_WEB_PORT = "8082";

    public void run(String dbMode) {
        try {
            boolean isPostgres = "postgres".equals(dbMode) || "postgresql".equals(dbMode);
            String configFile = isPostgres ? "hibernate-postgres.cfg.xml" : "hibernate-h2.cfg.xml";
            log.info("Запуск приложения в режиме БД: {} (конфиг: {})", dbMode, configFile);

            SessionFactory sessionFactory = new Configuration().configure(configFile).buildSessionFactory();
            Server h2WebServer = isPostgres ? null : startH2Console();

            AuthorRepository authorRepository = new AuthorRepository(sessionFactory);
            CategoryRepository categoryRepository = new CategoryRepository(sessionFactory);
            PublicationRepository publicationRepository = new PublicationRepository(sessionFactory);

            PublicationMapper publicationMapper = new PublicationMapper();
            AuthorMapper authorMapper = new AuthorMapper();
            CategoryMapper categoryMapper = new CategoryMapper();
            CommentMapper commentMapper = new CommentMapper();

            AuthorService authorService = new AuthorService(authorRepository, authorMapper);
            CategoryService categoryService = new CategoryService(categoryRepository, categoryMapper);
            CommentService commentService = new CommentService(authorService, commentMapper);

            HabrSyncService syncService = new HabrSyncService(
                    sessionFactory,
                    authorService,
                    categoryService,
                    commentService,
                    publicationRepository,
                    publicationMapper
            );

            HabrParser parser = new JsoupHabrParser();
            log.info("Используется парсер: {}", parser.getClass().getSimpleName());

            HabrSyncScheduler scheduler = new HabrSyncScheduler(parser, syncService, sessionFactory, publicationRepository);
            scheduler.start(0, SYNC_INTERVAL_SECONDS, TimeUnit.SECONDS);

            registerShutdownHook(scheduler, h2WebServer, sessionFactory);
        } catch (Exception e) {
            log.error("Критическая ошибка при запуске приложения", e);
        }
    }

    private Server startH2Console() throws Exception {
        Server server = Server.createWebServer("-web", "-webAllowOthers", "-webPort", H2_WEB_PORT).start();
        log.info("Веб-консоль H2 запущена: {}", server.getURL());
        return server;
    }

    private void registerShutdownHook(HabrSyncScheduler scheduler, Server h2WebServer,
                                      SessionFactory sessionFactory) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Завершение работы приложения...");
            scheduler.stop();
            if (h2WebServer != null) {
                h2WebServer.stop();
            }
            sessionFactory.close();
            log.info("Ресурсы успешно освобождены");
        }));
    }
}
