package ru.habr.hibernate.parser;

import ru.habr.hibernate.dto.ParsedPublicationDto;

import java.util.List;

public interface HabrParser {
    List<ParsedPublicationDto> parseArticles();
}
