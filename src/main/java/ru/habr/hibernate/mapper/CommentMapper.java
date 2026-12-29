package ru.habr.hibernate.mapper;

import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.entity.Comment;

public class CommentMapper {

    public Comment toCommentEntity(ParsedPublicationDto.ParsedCommentDto dto, Author author){
        if (dto == null){ return null; }
        Comment comment = new Comment();
        comment.setAuthor(author);
        comment.setText(dto.text());
        comment.setCreatedAt(dto.createdAt());
        return comment;
    }
}
