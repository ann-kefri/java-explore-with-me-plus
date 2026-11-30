package ru.practicum.event.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import ru.practicum.category.dto.CategoryDto;
import ru.practicum.event.model.EventState;
import ru.practicum.user.dto.UserShortDto;

import java.time.LocalDateTime;

public record EventFullDto(

        Long id,
        String annotation,
        CategoryDto category,
        Long confirmedRequests,

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime createdOn,

        String description,

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime eventDate,

        UserShortDto initiator,
        LocationDto location,
        Boolean paid,
        Integer participantLimit,

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime publishedOn,

        Boolean requestModeration,
        EventState state,
        String title,
        Long views
) {
        public EventFullDto withViews(long views) {
                return new EventFullDto(
                        id, annotation, category, confirmedRequests,
                        createdOn, description, eventDate, initiator,
                        location, paid, participantLimit, publishedOn,
                        requestModeration, state, title, views
                );
        }
}
