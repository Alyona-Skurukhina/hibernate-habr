package ru.habr.hibernate.service;

import lombok.extern.slf4j.Slf4j;
import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.mapper.AuthorMapper;
import ru.habr.hibernate.repository.AuthorRepository;

@Slf4j
public class AuthorService {

    private final AuthorRepository authorRepository;
    private final AuthorMapper authorMapper;

    public AuthorService(AuthorRepository authorRepository, AuthorMapper authorMapper) {
        this.authorRepository = authorRepository;
        this.authorMapper = authorMapper;
    }

    public Author findOrCreateAuthor(ParsedPublicationDto.ParsedAuthorDto authorDto) {
        if (authorDto == null) {
            return null;
        }
        return authorRepository.findByNickname(authorDto.nickname())
                .map(existingAuthor -> {
                    authorMapper.updateAuthorEntity(existingAuthor, authorDto);
                    return existingAuthor;
                })
                .orElseGet(() -> {
                    Author newAuthor = authorMapper.toAuthorEntity(authorDto);
                    Author savedAuthor = authorRepository.save(newAuthor);
                    log.info("Создан новый автор: {}", savedAuthor.getNickname());
                    return savedAuthor;
                });
    }
}
