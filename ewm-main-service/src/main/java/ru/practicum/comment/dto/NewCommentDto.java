package ru.practicum.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NewCommentDto(
        @NotNull
        Long eventId,

        @NotBlank
        @Size(min = 1, max = 2000)
        String text
) {
}