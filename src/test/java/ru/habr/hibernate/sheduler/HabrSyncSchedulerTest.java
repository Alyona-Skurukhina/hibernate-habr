package ru.habr.hibernate.sheduler;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.parser.HabrParser;
import ru.habr.hibernate.repository.PublicationRepository;
import ru.habr.hibernate.service.HabrSyncService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HabrSyncSchedulerTest {

    @Mock private HabrParser parser;
    @Mock private HabrSyncService syncService;
    @Mock private SessionFactory sessionFactory;
    @Mock private Session session;
    @Mock private Transaction transaction;
    @Mock private PublicationRepository publicationRepository;

    @Test
    void scheduler_shouldRunTaskPeriodicallyWithGivenInterval() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(3);
        AtomicInteger callCount = new AtomicInteger(0);

        when(sessionFactory.getCurrentSession()).thenReturn(session);
        when(session.beginTransaction()).thenReturn(transaction);
        when(publicationRepository.findAllWithDetails()).thenReturn(List.of());
        when(parser.parseArticles()).thenAnswer(inv -> {
            callCount.incrementAndGet();
            latch.countDown();
            return List.of();
        });

        HabrSyncScheduler scheduler = new HabrSyncScheduler(parser, syncService, sessionFactory, publicationRepository);
        scheduler.start(0, 50, TimeUnit.MILLISECONDS);

        boolean completed = latch.await(2, TimeUnit.SECONDS);
        scheduler.stop();

        assertTrue(completed, "Планировщик должен был выполнить задачу минимум 3 раза за заданный интервал");
        assertTrue(callCount.get() >= 3);
        verify(syncService, atLeast(3)).saveOrUpdateArticles(anyList());
    }

    @Test
    void scheduler_shouldSurviveFailureInFirstCycleAndContinueSubsequentCycles() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(3);
        AtomicInteger attempt = new AtomicInteger(0);

        ParsedPublicationDto dto = new ParsedPublicationDto(
                "Статья после сбоя",
                LocalDateTime.now(),
                5,
                100,
                "Превью",
                null,
                "https://habr.com",
                new ParsedPublicationDto.ParsedAuthorDto("user", "User", BigDecimal.ONE, 1),
                List.of(),
                List.of()
        );

        when(sessionFactory.getCurrentSession()).thenReturn(session);
        when(session.beginTransaction()).thenReturn(transaction);
        when(publicationRepository.findAllWithDetails()).thenReturn(List.of());

        when(parser.parseArticles()).thenAnswer(inv -> {
            int current = attempt.incrementAndGet();
            latch.countDown();
            if (current == 1) {
                throw new RuntimeException("Сбой сети при парсинге Habr!");
            }
            return List.of(dto);
        });

        HabrSyncScheduler scheduler = new HabrSyncScheduler(parser, syncService, sessionFactory, publicationRepository);
        scheduler.start(0, 50, TimeUnit.MILLISECONDS);

        boolean completed = latch.await(2, TimeUnit.SECONDS);
        scheduler.stop();

        assertTrue(completed, "Планировщик должен продолжать работу после падения в первом цикле");
        verify(syncService, atLeast(2)).saveOrUpdateArticles(List.of(dto));
    }
}
