package ru.practicum.comment.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.comment.dto.CommentDto;
import ru.practicum.comment.dto.NewCommentDto;
import ru.practicum.comment.dto.UpdateCommentRequest;
import ru.practicum.comment.mapper.CommentMapper;
import ru.practicum.comment.model.Comment;
import ru.practicum.comment.model.CommentStatus;
import ru.practicum.comment.repository.CommentRepository;
import ru.practicum.event.model.Event;
import ru.practicum.event.model.EventState;
import ru.practicum.event.repository.EventRepository;
import ru.practicum.exception.ConflictException;
import ru.practicum.exception.NotFoundException;
import ru.practicum.user.model.User;
import ru.practicum.user.repository.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentService {
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;

    public CommentDto addCommentToEvent(long authorId, NewCommentDto dto) {
        User user = userRepository.findById(authorId)
                .orElseThrow(() -> new NotFoundException("Author with id: " + authorId + "not found"));
        Event event = eventRepository.findById(dto.eventId())
                .orElseThrow(() -> new NotFoundException("Event with id: " + dto.eventId() + "not found"));
        Comment comment = new Comment();
        comment.setText(dto.text());
        comment.setEvent(event);
        comment.setStatus(CommentStatus.PENDING);
        comment.setAuthor(user);
        return CommentMapper.toDto(commentRepository.save(comment));
    }

    public List<CommentDto> getAllCommentsByUserId(long authorId) {
        checkUserExists(authorId);
        List<Comment> comments = commentRepository.findAllByAuthorId(authorId);
        return comments.stream()
                .map(CommentMapper::toDto)
                .toList();
    }

    public List<CommentDto> getAllPublishedComments(long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + " was not found"));
        if (!event.getState().equals(EventState.PUBLISHED)) {
            throw new ConflictException("Event not exist");
        }
        List<Comment> comments = commentRepository.findAllByEventIdAndStatus(eventId, CommentStatus.PUBLISHED);
        return comments.stream()
                .map(CommentMapper::toDto)
                .toList();
    }

    public CommentDto editMyComment(long authorId, long commentId, UpdateCommentRequest request) {
        if (request.text() == null || request.text().isEmpty()) {
            throw new ConflictException("Text is empty");
        }
        checkUserExists(authorId);
        Comment comment = getComment(authorId, commentId);
        comment.setText(request.text());
        return CommentMapper.toDto(commentRepository.save(comment));
    }

    public void deleteComment(long authorId, long commentId) {
        commentRepository.delete(getComment(authorId, commentId));
    }

    private Comment getComment(long authorId, long commentId) {
        return commentRepository.findByIdAndAuthorId(commentId, authorId)
                .orElseThrow(() -> new NotFoundException("Comment with comentId and authorId:"
                        + commentId + " " + authorId + "not found"));
    }

    private void checkUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException(
                    "User with id=" + userId + " was not found"
            );
        }
    }


}
