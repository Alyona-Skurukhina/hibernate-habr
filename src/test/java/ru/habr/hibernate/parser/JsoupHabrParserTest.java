package ru.habr.hibernate.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.dto.ParsedPublicationDto;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsoupHabrParserTest {

    private Document loadHtmlResource(String path) throws IOException {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(is, "Ресурс не найден: " + path);
            String html = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return Jsoup.parse(html, "https://habr.com");
        }
    }

//    @Test
//    void parseArticlesFromDocument_shouldParseRealSavedHabrPage() throws IOException {
//        Document realHabrDoc = loadHtmlResource("html/all_article_habr.html");
//
//        JsoupHabrParser parser = new JsoupHabrParser();
//        List<ParsedPublicationDto> articles = parser.parseArticlesFromDocument(realHabrDoc, url -> null);
//
//        assertFalse(articles.isEmpty(), "Парсер должен извлечь статьи с реальной сохраненной страницы Хабра");
//        assertTrue(articles.size() >= 10, "На странице ленты Хабра обычно около 20 статей");
//
//        ParsedPublicationDto firstArticle = articles.get(0);
//        assertNotNull(firstArticle.title());
//        assertFalse(firstArticle.title().isBlank());
//        assertNotNull(firstArticle.author());
//        assertFalse(firstArticle.author().nickname().isBlank());
//        assertFalse(firstArticle.categories().isEmpty());
//    }


    @Test
    void parseArticlesFromDocument_shouldParseFeedPage1AndTopLevelComments() throws IOException {
        Document feedDoc = loadHtmlResource("html/habr_feed_page1.html");
        Document commentsDoc = loadHtmlResource("html/habr_comments_1001.html");

        JsoupHabrParser parser = new JsoupHabrParser();
        List<ParsedPublicationDto> articles = parser.parseArticlesFromDocument(
                feedDoc,
                url -> commentsDoc
        );

        assertEquals(1, articles.size());
        ParsedPublicationDto article = articles.get(0);
        assertEquals("Разбор Hibernate 7 и H2", article.title());
        assertEquals("https://habr.com/ru/articles/1125872/", article.fullTextUrl());
        assertEquals(7, article.readingTime());
        assertEquals(12500, article.viewsCount());
        assertEquals("java_guru", article.author().nickname());
        assertEquals(2, article.categories().size());
        assertEquals("java", article.categories().get(0).slug());
        assertEquals("Java", article.categories().get(0).title());

        // Проверяем, что распарсился только комментарий 1-го уровня, а вложенный проигнорирован
        assertEquals(1, article.comments().size());
        assertEquals("reader_one", article.comments().get(0).author().nickname());
        assertEquals("Отличная статья, спасибо!", article.comments().get(0).text());
    }

    @Test
    void parseArticlesFromDocument_shouldParseMillionsViewsAndSkipBrokenCards() throws IOException {
        Document feedDoc = loadHtmlResource("html/habr_feed_page2.html");

        JsoupHabrParser parser = new JsoupHabrParser();
        List<ParsedPublicationDto> articles = parser.parseArticlesFromDocument(feedDoc, url -> null);

        assertEquals(1, articles.size());
        ParsedPublicationDto article = articles.get(0);
        assertEquals("Юнит-тестирование с JUnit 5 и Mockito", article.title());
        assertEquals(1_200_000, article.viewsCount());
        assertEquals("unknown", article.author().nickname());
        assertEquals("testing-tools", article.categories().get(0).slug());
    }

    @Test
    void mockHabrParser_shouldReturnSampleData() {
        MockHabrParser mockParser = new MockHabrParser();
        List<ParsedPublicationDto> articles = mockParser.parseArticles();
        assertEquals(1, articles.size());
        assertEquals("ivan_dev", articles.get(0).author().nickname());
    }
}
