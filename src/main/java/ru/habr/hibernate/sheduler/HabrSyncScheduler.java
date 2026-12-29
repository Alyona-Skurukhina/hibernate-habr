package ru.habr.hibernate.sheduler;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.parser.HabrParser;
import ru.habr.hibernate.repository.PublicationRepository;
import ru.habr.hibernate.service.HabrSyncService;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class HabrSyncScheduler {

    private final HabrParser parser;
    private final HabrSyncService syncService;
    private final SessionFactory sessionFactory;
    private final PublicationRepository publicationRepository;
    private final ScheduledExecutorService executor;

    public HabrSyncScheduler(HabrParser parser,
                             HabrSyncService syncService,
                             SessionFactory sessionFactory,
                             PublicationRepository publicationRepository) {
        this(parser, syncService, sessionFactory, publicationRepository, Executors.newSingleThreadScheduledExecutor());
    }

    public HabrSyncScheduler(HabrParser parser,
                             HabrSyncService syncService,
                             SessionFactory sessionFactory,
                             PublicationRepository publicationRepository,
                             ScheduledExecutorService executor) {
        this.parser = parser;
        this.syncService = syncService;
        this.sessionFactory = sessionFactory;
        this.publicationRepository = publicationRepository;
        this.executor = executor;
    }

    public void start(long initialDelay, long delay, TimeUnit unit) {
        executor.scheduleWithFixedDelay(this::runSyncCycle, initialDelay, delay, unit);
    }

    public void runSyncCycle() {
        try {
            List<ParsedPublicationDto> articles = parser.parseArticles();
            syncService.saveOrUpdateArticles(articles);

            Session session = sessionFactory.getCurrentSession();
            Transaction tx = session.beginTransaction();
            try {
                var savedPublications = publicationRepository.findAllWithDetails();
                log.info("Найдено {} статей в базе", savedPublications.size());
                tx.commit();
            } catch (Exception e) {
                if (tx != null && tx.isActive()) {
                    tx.rollback();
                }
                throw e;
            }
        } catch (Exception e) {
            log.error("Ошибка при выполнении фоновой задачи синхронизации", e);
        }
    }

    public void stop() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
