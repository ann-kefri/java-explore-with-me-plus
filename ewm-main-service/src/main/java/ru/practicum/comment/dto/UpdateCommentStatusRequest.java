package ru.practicum.comment.dto;

import jakarta.validation.constraints.NotNull;
import ru.practicum.comment.model.CommentStatus;

public record UpdateCommentStatusRequest(
        @NotNull
        CommentStatus status
) {
}
