package ru.practicum.comment.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.comment.dto.CommentDto;
import ru.practicum.comment.dto.NewCommentDto;
import ru.practicum.comment.dto.UpdateCommentRequest;
import ru.practicum.comment.dto.UpdateCommentStatusRequest;
import ru.practicum.comment.mapper.CommentMapper;
import ru.practicum.comment.model.Comment;
import ru.practicum.comment.model.CommentStatus;
import ru.practicum.comment.repository.CommentRepository;
import ru.practicum.common.OffsetPageRequest;
import ru.practicum.event.model.Event;
import ru.practicum.event.model.EventState;
import ru.practicum.event.repository.EventRepository;
import ru.practicum.exception.BadRequestException;
import ru.practicum.exception.ConflictException;
import ru.practicum.exception.NotFoundException;
import ru.practicum.user.model.User;
import ru.practicum.user.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentService {
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;

    @Transactional
    public CommentDto addCommentToEvent(long authorId, NewCommentDto dto) {
        User user = userRepository.findById(authorId)
                .orElseThrow(() -> new NotFoundException("Author with id: " + authorId + " not found"));
        Event event = eventRepository.findById(dto.eventId())
                .orElseThrow(() -> new NotFoundException("Event with id: " + dto.eventId() + " not found"));
        if (!event.getState().equals(EventState.PUBLISHED)) {
            throw new ConflictException("Event not published");
        }
        Comment comment = new Comment();
        comment.setText(dto.text());
        comment.setEvent(event);
        comment.setStatus(CommentStatus.PENDING);
        comment.setAuthor(user);
        comment.setCreated(LocalDateTime.now());
        return CommentMapper.toDto(commentRepository.save(comment));
    }

    @Transactional(readOnly = true)
    public List<CommentDto> getAllCommentsByUserId(long authorId, int from, int size) {
        checkUserExists(authorId);
        Pageable pageable = new OffsetPageRequest(from, size, Sort.by(Sort.Direction.DESC, "created"));
        return commentRepository.findAllByAuthorId(authorId, pageable).stream()
                .map(CommentMapper::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CommentDto> getAllPublishedComments(long eventId, int from, int size) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + " was not found"));
        if (!event.getState().equals(EventState.PUBLISHED)) {
            throw new NotFoundException("Event not exist");
        }
        Pageable pageable = new OffsetPageRequest(from, size, Sort.by(Sort.Direction.DESC, "created"));
        return commentRepository.findAllByEventIdAndStatus(eventId, CommentStatus.PUBLISHED, pageable).stream()
                .map(CommentMapper::toDto)
                .toList();
    }

    @Transactional
    public CommentDto editMyComment(long authorId, long commentId, UpdateCommentRequest request) {
        checkUserExists(authorId);
        Comment comment = getComment(authorId, commentId);
        comment.setText(request.text());
        comment.setStatus(CommentStatus.PENDING);
        return CommentMapper.toDto(commentRepository.save(comment));
    }

    @Transactional
    public void deleteComment(long authorId, long commentId) {
        commentRepository.delete(getComment(authorId, commentId));
    }

    @Transactional(readOnly = true)
    public List<CommentDto> getCommentsForAdmin(CommentStatus status, Long eventId, int from, int size) {
        Pageable pageable = new OffsetPageRequest(from, size, Sort.by(Sort.Direction.DESC, "created"));

        List<Comment> comments;
        if (status != null && eventId != null) {
            comments = commentRepository.findAllByEventIdAndStatus(eventId, status, pageable);
        } else if (status != null) {
            comments = commentRepository.findAllByStatus(status, pageable);
        } else if (eventId != null) {
            comments = commentRepository.findAllByEventId(eventId, pageable);
        } else {
            comments = commentRepository.findAllWithAuthor(pageable);
        }

        return comments.stream()
                .map(CommentMapper::toDto)
                .toList();
    }

    @Transactional
    public CommentDto updateCommentStatus(long commentId, UpdateCommentStatusRequest request) {
        if (request.status() == CommentStatus.PENDING) {
            throw new BadRequestException("Comment can only be published or rejected, not set back to PENDING");
        }
        Comment comment = commentRepository.findByIdWithAuthor(commentId)
                .orElseThrow(() -> new NotFoundException("Comment with id=" + commentId + " was not found"));
        comment.setStatus(request.status());
        return CommentMapper.toDto(commentRepository.save(comment));
    }

    @Transactional
    public void deleteCommentByAdmin(long commentId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new NotFoundException("Comment with id=" + commentId + " was not found"));
        commentRepository.delete(comment);
    }

    private void checkUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException(
                    "User with id = " + userId + " was not found"
            );
        }
    }

    private Comment getComment(long authorId, long commentId) {
        return commentRepository.findByIdAndAuthorId(commentId, authorId)
                .orElseThrow(() -> new NotFoundException("Comment with comentId and authorId:"
                        + commentId + " " + authorId + " not found"));
    }
}
