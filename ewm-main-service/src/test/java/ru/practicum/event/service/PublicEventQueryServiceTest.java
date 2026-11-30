package ru.practicum.event.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import ru.practicum.event.dto.EventFullDto;
import ru.practicum.event.dto.EventShortDto;
import ru.practicum.event.mapper.EventMapper;
import ru.practicum.event.model.Event;
import ru.practicum.event.model.EventState;
import ru.practicum.event.repository.EventRepository;
import ru.practicum.exception.NotFoundException;
import ru.practicum.request.model.RequestStatus;
import ru.practicum.request.repository.ParticipationRequestRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicEventQueryServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private ParticipationRequestRepository requestRepository;

    @Mock
    private EventMapper eventMapper;

    @InjectMocks
    private PublicEventQueryService queryService;

    @Test
    void getEvent_shouldReturnPublishedEventWithConfirmedRequests() {
        Event event = event(1L, EventState.PUBLISHED);
        EventFullDto dto = mock(EventFullDto.class);

        when(eventRepository.findById(1L))
                .thenReturn(Optional.of(event));

        when(requestRepository.countByEventIdAndStatus(
                1L, RequestStatus.CONFIRMED
        )).thenReturn(3L);

        when(eventMapper.toFullDto(event, 3L, 0L))
                .thenReturn(dto);

        EventFullDto result = queryService.getEvent(1L);

        assertSame(dto, result);
        verify(eventMapper).toFullDto(event, 3L, 0L);
    }

    @Test
    void getEvent_shouldRejectPendingEvent() {
        when(eventRepository.findById(2L))
                .thenReturn(Optional.of(event(2L, EventState.PENDING)));

        assertThrows(
                NotFoundException.class,
                () -> queryService.getEvent(2L)
        );

        verifyNoInteractions(requestRepository, eventMapper);
    }

    @Test
    void getEvent_shouldRejectCanceledEvent() {
        when(eventRepository.findById(3L))
                .thenReturn(Optional.of(event(3L, EventState.CANCELED)));

        assertThrows(
                NotFoundException.class,
                () -> queryService.getEvent(3L)
        );

        verifyNoInteractions(requestRepository, eventMapper);
    }

    @Test
    void getEvent_shouldRejectUnknownId() {
        when(eventRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> queryService.getEvent(99L)
        );

        verifyNoInteractions(requestRepository, eventMapper);
    }

    @Test
    void getEvents_shouldMapPagedEvents() {
        Event first = event(1L, EventState.PUBLISHED);
        Event second = event(2L, EventState.PUBLISHED);

        EventShortDto firstDto = mock(EventShortDto.class);
        EventShortDto secondDto = mock(EventShortDto.class);

        when(eventRepository.findAll(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(first, second)));

        when(eventMapper.toShortDto(first, 0L, 0L))
                .thenReturn(firstDto);

        when(eventMapper.toShortDto(second, 0L, 0L))
                .thenReturn(secondDto);

        List<EventShortDto> result = queryService.getEvents(
                Specification.where(null),
                Pageable.ofSize(10)
        );

        assertEquals(2, result.size());
        assertSame(firstDto, result.get(0));
        assertSame(secondDto, result.get(1));
    }

    @Test
    void getEventIds_shouldReturnOnlyIds() {
        Specification<Event> specification =
                (root, query, cb) -> cb.conjunction();

        when(eventRepository.findIds(specification))
                .thenReturn(List.of(1L, 2L, 3L));

        List<Long> result = queryService.getEventIds(specification);

        assertEquals(List.of(1L, 2L, 3L), result);
        verify(eventRepository).findIds(specification);
    }

    @Test
    void getEventsByIds_shouldPreserveRequestedOrder() {
        Event first = event(1L, EventState.PUBLISHED);
        Event second = event(2L, EventState.PUBLISHED);

        EventShortDto firstDto = shortDto(1L);
        EventShortDto secondDto = shortDto(2L);

        when(eventRepository.findAllByIdWithDetails(List.of(2L, 1L)))
                .thenReturn(List.of(first, second));

        when(eventMapper.toShortDto(first, 0L, 0L))
                .thenReturn(firstDto);

        when(eventMapper.toShortDto(second, 0L, 0L))
                .thenReturn(secondDto);

        List<EventShortDto> result =
                queryService.getEventsByIds(List.of(2L, 1L));

        assertEquals(List.of(2L, 1L),
                result.stream().map(EventShortDto::id).toList());
    }

    @Test
    void getEventsByIds_shouldSkipDatabaseCallForEmptyIds() {
        List<EventShortDto> result =
                queryService.getEventsByIds(List.of());

        assertTrue(result.isEmpty());

        verify(eventRepository, never())
                .findAllByIdWithDetails(any());
    }

    private Event event(Long id, EventState state) {
        Event event = new Event();
        event.setId(id);
        event.setState(state);
        return event;
    }

    private EventShortDto shortDto(Long id) {
        EventShortDto dto = mock(EventShortDto.class);
        when(dto.id()).thenReturn(id);
        return dto;
    }
}
