package ru.habr.hibernate.parser;

import ru.habr.hibernate.dto.ParsedPublicationDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class MockHabrParser implements HabrParser{

    @Override
    public List<ParsedPublicationDto> parseArticles() {
        return List.of(
                new ParsedPublicationDto(
                        "Тестовая статья",
                        LocalDateTime.now(),
                        5,
                        100,
                        "Краткий текст",
                        "https://img.url",
                        "https://habr.com",
                        new ParsedPublicationDto.ParsedAuthorDto("ivan_dev", "Иван Иванов", new BigDecimal("45.50"), 1200),
                        List.of(new ParsedPublicationDto.ParsedCategoryDto("java", "Java")),
                        List.of(new ParsedPublicationDto.ParsedCommentDto(
                                "aaa",
                                LocalDateTime.now(),
                                new ParsedPublicationDto.ParsedAuthorDto("ivan_dev", "Иван Иванов", new BigDecimal("45.50"), 1200)))
                )
        );
    }
}
