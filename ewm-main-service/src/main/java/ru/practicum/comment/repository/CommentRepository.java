package ru.practicum.comment.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.practicum.comment.model.Comment;
import ru.practicum.comment.model.CommentStatus;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findAllByAuthorId(long authorId, Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    List<Comment> findAllByEventIdAndStatus(long eventId, CommentStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"author"})
    Optional<Comment> findByIdAndAuthorId(long id, long authorId);

    @EntityGraph(attributePaths = "author")
    List<Comment> findAllByStatus(CommentStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "author")
    List<Comment> findAllByEventId(long eventId, Pageable pageable);

    @EntityGraph(attributePaths = "author")
    @Query("select c from Comment c")
    List<Comment> findAllWithAuthor(Pageable pageable);

    @EntityGraph(attributePaths = "author")
    @Query("select c from Comment c where c.id = :id")
    Optional<Comment> findByIdWithAuthor(@Param("id") long id);
}
