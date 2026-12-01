package ru.practicum.comment.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.practicum.comment.model.Comment;
import ru.practicum.comment.model.CommentStatus;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findAllByAuthorId(long authorId, Pageable pageable);

    List<Comment> findAllByEventIdAndStatus(long eventId, CommentStatus status, Pageable pageable);

    Optional<Comment> findByIdAndAuthorId(long id, long authorId);

}
