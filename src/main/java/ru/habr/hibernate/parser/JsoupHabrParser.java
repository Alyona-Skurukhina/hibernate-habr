package ru.habr.hibernate.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import ru.habr.hibernate.dto.ParsedPublicationDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public class JsoupHabrParser implements HabrParser {

    private static final String HABR_URL = "https://habr.com";
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    @Override
    public List<ParsedPublicationDto> parseArticles() {
        try {
            log.info("Подключение к странице Habr: {}", HABR_URL);
            Document doc = Jsoup.connect(HABR_URL)
                    .userAgent(USER_AGENT)
                    .timeout(10000)
                    .get();

            return parseArticlesFromDocument(doc, this::loadCommentsDocument);
        } catch (Exception e) {
            log.error("Ошибка при загрузке ленты статей Habr: {}", e.getMessage());
            return List.of();
        }
    }

    public List<ParsedPublicationDto> parseArticlesFromDocument(Document doc, Function<String, Document> commentsLoader) {
        List<ParsedPublicationDto> result = new ArrayList<>();
        Elements articleElements = doc.select("article.tm-articles-list__item");
        log.info("На странице найдено {} карточек статей", articleElements.size());

        for (Element articleEl : articleElements) {
            try {
                Element titleLink = articleEl.selectFirst("a.tm-title__link");
                if (titleLink == null) {
                    continue;
                }
                String title = titleLink.text().trim();
                String fullTextUrl = titleLink.absUrl("href");
                if (fullTextUrl.isEmpty()) {
                    fullTextUrl = titleLink.attr("href");
                }

                LocalDateTime publishedAt = LocalDateTime.now();
                Element timeEl = articleEl.selectFirst("time[datetime]");
                if (timeEl != null) {
                    String dtStr = timeEl.attr("datetime");
                    if (!dtStr.isEmpty()) {
                        publishedAt = OffsetDateTime.parse(dtStr).toLocalDateTime();
                    }
                }

                int readingTime = 0;
                Element readTimeEl = articleEl.selectFirst(".tm-article-reading-time__label");
                if (readTimeEl != null) {
                    readingTime = extractFirstInt(readTimeEl.text());
                }

                int viewsCount = 0;
                Element viewsEl = articleEl.selectFirst(".tm-icon-counter__value");
                if (viewsEl != null) {
                    viewsCount = parseViewsCount(viewsEl.text());
                }

                String previewText = "";
                Element bodyEl = articleEl.selectFirst(".article-formatted-body");
                if (bodyEl != null) {
                    previewText = bodyEl.text().trim();
                }

                String imageUrl = null;
                Element imgEl = articleEl.selectFirst(".tm-article-snippet__cover img, .article-formatted-body img");
                if (imgEl != null) {
                    String src = imgEl.absUrl("src");
                    if (src.isEmpty()) {
                        src = imgEl.attr("src");
                    }
                    if (!src.isEmpty()) {
                        imageUrl = src;
                    }
                }

                Element authorEl = articleEl.selectFirst(".tm-user-info__username");
                String nickname = (authorEl != null && !authorEl.text().isBlank())
                        ? authorEl.text().trim()
                        : "unknown";
                ParsedPublicationDto.ParsedAuthorDto authorDto = new ParsedPublicationDto.ParsedAuthorDto(
                        nickname,
                        nickname,
                        BigDecimal.ZERO,
                        0
                );

                List<ParsedPublicationDto.ParsedCategoryDto> categories = new ArrayList<>();
                Elements hubElements = articleEl.select("a.tm-publication-hub__link");
                for (Element hub : hubElements) {
                    String hubTitle = hub.text().replace("*", "").trim();
                    String href = hub.attr("href");
                    String slug = extractSlug(href, hubTitle);
                    categories.add(new ParsedPublicationDto.ParsedCategoryDto(slug, hubTitle));
                }

                Document commentsDoc = commentsLoader != null ? commentsLoader.apply(fullTextUrl) : null;
                List<ParsedPublicationDto.ParsedCommentDto> comments = parseFirstLevelCommentsFromDoc(fullTextUrl, commentsDoc);

                result.add(new ParsedPublicationDto(
                        title, publishedAt, readingTime, viewsCount,
                        previewText, imageUrl, fullTextUrl, authorDto, categories, comments
                ));
            } catch (Exception e) {
                log.warn("Не удалось распарсить отдельную карточку статьи: {}", e.getMessage());
            }
        }
        return result;
    }

    private Document loadCommentsDocument(String fullTextUrl) {
        if (fullTextUrl == null || fullTextUrl.isBlank()) {
            return null;
        }
        String commentsUrl = fullTextUrl.replaceAll("/+$", "") + "/comments/";
        try {
            Thread.sleep(300);
            return Jsoup.connect(commentsUrl)
                    .userAgent(USER_AGENT)
                    .timeout(10000)
                    .get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.warn("Не удалось загрузить комментарии для {}: {}", commentsUrl, e.getMessage());
            return null;
        }
    }

    private List<ParsedPublicationDto.ParsedCommentDto> parseFirstLevelCommentsFromDoc(String fullTextUrl, Document commentsDoc) {
        List<ParsedPublicationDto.ParsedCommentDto> comments = new ArrayList<>();
        if (commentsDoc == null) {
            return comments;
        }

        Elements topLevelComments = commentsDoc.select("section.tm-comment-thread > article.tm-comment-thread__comment");
        for (Element commentEl : topLevelComments) {
            if (commentEl.closest(".tm-comment-thread__children") != null) {
                continue;
            }
            Element bodyEl = commentEl.selectFirst(".tm-comment__body-content");
            if (bodyEl == null || bodyEl.text().isBlank()) {
                continue;
            }
            String text = bodyEl.text().trim();
            Element authorEl = commentEl.selectFirst(".tm-user-info__username");
            String nickname = (authorEl != null && !authorEl.text().isBlank())
                    ? authorEl.text().trim()
                    : "unknown";
            ParsedPublicationDto.ParsedAuthorDto authorDto = new ParsedPublicationDto.ParsedAuthorDto(
                    nickname, nickname, BigDecimal.ZERO, 0
            );
            LocalDateTime createdAt = LocalDateTime.now();
            Element timeEl = commentEl.selectFirst("time[datetime]");
            if (timeEl != null && !timeEl.attr("datetime").isEmpty()) {
                createdAt = OffsetDateTime.parse(timeEl.attr("datetime")).toLocalDateTime();
            }
            comments.add(new ParsedPublicationDto.ParsedCommentDto(text, createdAt, authorDto));
        }
        log.info("Для статьи {} найдено {} комментариев первого уровня", fullTextUrl, comments.size());
        return comments;
    }

    private int extractFirstInt(String text) {
        Matcher m = Pattern.compile("(\\d+)").matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private int parseViewsCount(String rawText) {
        String cleaned = rawText.trim().toUpperCase().replace(",", ".");
        try {
            if (cleaned.endsWith("K")) {
                return (int) (Double.parseDouble(cleaned.replace("K", "")) * 1_000);
            } else if (cleaned.endsWith("M")) {
                return (int) (Double.parseDouble(cleaned.replace("M", "")) * 1_000_000);
            } else {
                return extractFirstInt(cleaned);
            }
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String extractSlug(String href, String fallbackTitle) {
        if (href != null && !href.isBlank()) {
            String[] parts = href.replaceAll("/+$", "").split("/");
            if (parts.length > 0 && !parts[parts.length - 1].isBlank()) {
                return parts[parts.length - 1].toLowerCase();
            }
        }
        return fallbackTitle.toLowerCase().replaceAll("[^a-zа-я0-9]+", "-");
    }
}
