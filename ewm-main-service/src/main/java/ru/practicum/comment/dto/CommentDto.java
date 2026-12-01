package ru.practicum.comment.dto;

import ru.practicum.comment.model.CommentStatus;
import ru.practicum.user.dto.UserShortDto;

import java.time.LocalDateTime;

public record CommentDto(
        Long id,
        String text,
        Long eventId,
        UserShortDto author,
        CommentStatus status,
        LocalDateTime createdOn
) {
}