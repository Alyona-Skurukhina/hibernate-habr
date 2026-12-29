package ru.habr.hibernate.service;

import ru.habr.hibernate.dto.ParsedPublicationDto;
import ru.habr.hibernate.entity.Author;
import ru.habr.hibernate.entity.Comment;
import ru.habr.hibernate.mapper.CommentMapper;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CommentService {
    private final AuthorService authorService;
    private final CommentMapper commentMapper;

    public CommentService(AuthorService authorService, CommentMapper commentMapper){
        this.commentMapper = commentMapper;
        this.authorService = authorService;
    }

    public Set<Comment> findOrCreateComments(List<ParsedPublicationDto.ParsedCommentDto> commentDtos) {
        Set<Comment> comments = new HashSet<>();
        if (commentDtos == null) {
            return comments;
        }
        for (ParsedPublicationDto.ParsedCommentDto comDto : commentDtos) {
            if (comDto == null) {
                continue;
            }
            Author comAuthor = authorService.findOrCreateAuthor(comDto.author());
            Comment comment = commentMapper.toCommentEntity(comDto, comAuthor);
            if (comment != null) {comments.add(comment);}
        }
        return comments;
    }
}

