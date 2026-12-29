package ru.habr.hibernate.mapper;

import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;

public class AuthorMapper {

    public Author toAuthorEntity(ParsedPublicationDto.ParsedAuthorDto dto) {
        if (dto == null) return null;
        Author author = new Author();
        author.setNickname(dto.nickname());
        author.setName(dto.name());
        author.setRating(dto.rating());
        author.setFollowersCount(dto.followersCount());
        return author;
    }

    public void updateAuthorEntity(Author target, ParsedPublicationDto.ParsedAuthorDto dto){
        if (target == null || dto == null) {return; }
        target.setName(dto.name());
        target.setRating(dto.rating());
        target.setFollowersCount(dto.followersCount());
    }
}
