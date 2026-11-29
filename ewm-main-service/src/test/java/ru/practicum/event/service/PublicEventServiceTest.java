package ru.practicum.event.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import ru.practicum.event.dto.EventFullDto;
import ru.practicum.event.dto.EventShortDto;
import ru.practicum.event.model.EventSort;
import ru.practicum.exception.NotFoundException;
import ru.practicum.stats.client.StatsClient;
import ru.practicum.stats.dto.ViewStats;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicEventServiceTest {

    private static final String TEST_IP = "127.0.0.1";

    private static final LocalDateTime STATS_START =
            LocalDateTime.of(2000, 1, 1, 0, 0);

    @Mock
    private PublicEventQueryService queryService;

    @Mock
    private StatsClient statsClient;

    @InjectMocks
    private PublicEventService eventService;

    @Test
    void getEvent_shouldReturnPublishedEvent() {
        EventFullDto event = mock(EventFullDto.class);
        EventFullDto expected = mock(EventFullDto.class);

        when(queryService.getEvent(1L)).thenReturn(event);
        when(event.withViews(0L)).thenReturn(expected);

        EventFullDto result = eventService.getEvent(1L, TEST_IP);

        assertSame(expected, result);
        verify(queryService).getEvent(1L);

        verify(statsClient).hit(argThat(hit ->
                "ewm-main-service".equals(hit.getApp())
                && "/events/1".equals(hit.getUri())
                && TEST_IP.equals(hit.getIp())
                && hit.getTimestamp() != null
        ));

        verify(statsClient).getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1")),
                eq(true)
        );
    }

    @Test
    void getEvent_shouldReturnActualViews() {
        EventFullDto event = mock(EventFullDto.class);
        EventFullDto expected = mock(EventFullDto.class);

        when(queryService.getEvent(1L)).thenReturn(event);
        when(statsClient.getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1")),
                eq(true)
        )).thenReturn(List.of(viewStats(1L, 5L)));

        when(event.withViews(5L)).thenReturn(expected);

        EventFullDto result = eventService.getEvent(1L, TEST_IP);

        assertSame(expected, result);
        verify(statsClient).hit(any());
        verify(event).withViews(5L);
    }

    @Test
    void getEvent_shouldPreserveConfirmedRequests() {
        EventFullDto event = mock(EventFullDto.class);
        EventFullDto expected = mock(EventFullDto.class);

        when(queryService.getEvent(1L)).thenReturn(event);
        when(event.withViews(0L)).thenReturn(expected);

        EventFullDto result = eventService.getEvent(1L, TEST_IP);

        assertSame(expected, result);
        verify(queryService).getEvent(1L);
        verify(event).withViews(0L);
    }

    @Test
    void getEvent_shouldNotReturnPendingEvent() {
        when(queryService.getEvent(2L))
                .thenThrow(new NotFoundException("Event not found"));

        assertThrows(
                NotFoundException.class,
                () -> eventService.getEvent(2L, TEST_IP)
        );

        verifyNoInteractions(statsClient);
    }

    @Test
    void getEvent_shouldNotReturnCanceledEvent() {
        when(queryService.getEvent(3L))
                .thenThrow(new NotFoundException("Event not found"));

        assertThrows(
                NotFoundException.class,
                () -> eventService.getEvent(3L, TEST_IP)
        );

        verifyNoInteractions(statsClient);
    }

    @Test
    void getEvent_shouldReturnNotFoundForUnknownId() {
        when(queryService.getEvent(99L))
                .thenThrow(new NotFoundException("Event not found"));

        assertThrows(
                NotFoundException.class,
                () -> eventService.getEvent(99L, TEST_IP)
        );

        verifyNoInteractions(statsClient);
    }

    @Test
    void getEvents_shouldReturnPublishedEvents() {
        EventShortDto event = shortDto(1L);
        EventShortDto expected = mock(EventShortDto.class);

        when(queryService.getEvents(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(List.of(event));

        when(event.withViews(0L)).thenReturn(expected);

        List<EventShortDto> result = eventService.getEvents(
                null, null, null, null, null,
                0, 10, EventSort.EVENT_DATE, false, TEST_IP
        );

        assertEquals(1, result.size());
        assertSame(expected, result.getFirst());

        verify(statsClient).getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1")),
                eq(true)
        );
    }

    @Test
    void getEvents_shouldRejectInvalidPagination() {
        assertThrows(
                IllegalArgumentException.class,
                () -> eventService.getEvents(
                        null, null, null, null, null,
                        -1, 10, EventSort.EVENT_DATE, false, TEST_IP
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> eventService.getEvents(
                        null, null, null, null, null,
                        0, 0, EventSort.EVENT_DATE, false, TEST_IP
                )
        );

        verifyNoInteractions(queryService, statsClient);
    }

    @Test
    void getEvents_shouldRejectInvalidDateRange() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 10, 12, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 1, 12, 0);

        assertThrows(
                IllegalArgumentException.class,
                () -> eventService.getEvents(
                        null, null, null, start, end,
                        0, 10, EventSort.EVENT_DATE, false, TEST_IP
                )
        );

        verifyNoInteractions(queryService, statsClient);
    }

    @Test
    void getEvents_shouldReturnViewsForMultipleEvents() {
        EventShortDto first = shortDto(1L);
        EventShortDto second = shortDto(2L);
        EventShortDto third = shortDto(3L);

        when(queryService.getEvents(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(List.of(first, second, third));

        when(statsClient.getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1", "/events/2", "/events/3")),
                eq(true)
        )).thenReturn(List.of(
                viewStats(1L, 5L),
                viewStats(2L, 2L)
        ));

        List<EventShortDto> result = eventService.getEvents(
                null, null, null, null, null,
                0, 10, EventSort.EVENT_DATE, false, TEST_IP
        );

        assertEquals(3, result.size());

        verify(first).withViews(5L);
        verify(second).withViews(2L);
        verify(third).withViews(0L);
    }

    @Test
    void getEvents_shouldSortByViewsBeforePagination() {
        when(queryService.getEventIds(any(Specification.class)))
                .thenReturn(List.of(1L, 2L, 3L));

        when(statsClient.getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1", "/events/2", "/events/3")),
                eq(true)
        )).thenReturn(List.of(
                viewStats(1L, 2L),
                viewStats(2L, 5L),
                viewStats(3L, 10L)
        ));

        EventShortDto event = shortDto(3L);
        EventShortDto expected = mock(EventShortDto.class);

        when(queryService.getEventsByIds(List.of(3L)))
                .thenReturn(List.of(event));
        when(event.withViews(10L)).thenReturn(expected);

        List<EventShortDto> result = eventService.getEvents(
                null, null, null, null, null,
                0, 1, EventSort.VIEWS, false, TEST_IP
        );

        assertEquals(1, result.size());
        assertSame(expected, result.getFirst());

        verify(queryService).getEventIds(any(Specification.class));
        verify(queryService).getEventsByIds(List.of(3L));
        verify(queryService, never()).getEvents(
                any(Specification.class),
                any(Pageable.class)
        );

        verify(statsClient, times(1)).getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1", "/events/2", "/events/3")),
                eq(true)
        );
    }

    @Test
    void getEvents_shouldReturnSecondPageSortedByViews() {
        when(queryService.getEventIds(any(Specification.class)))
                .thenReturn(List.of(1L, 2L, 3L));

        when(statsClient.getStats(
                eq(STATS_START),
                any(LocalDateTime.class),
                eq(List.of("/events/1", "/events/2", "/events/3")),
                eq(true)
        )).thenReturn(List.of(
                viewStats(1L, 2L),
                viewStats(2L, 5L),
                viewStats(3L, 10L)
        ));

        EventShortDto event = shortDto(2L);
        EventShortDto expected = mock(EventShortDto.class);

        when(queryService.getEventsByIds(List.of(2L)))
                .thenReturn(List.of(event));
        when(event.withViews(5L)).thenReturn(expected);

        List<EventShortDto> result = eventService.getEvents(
                null, null, null, null, null,
                1, 1, EventSort.VIEWS, false, TEST_IP
        );

        assertEquals(1, result.size());
        assertSame(expected, result.getFirst());

        verify(queryService).getEventsByIds(List.of(2L));
        verify(event).withViews(5L);
    }

    @Test
    void getEvents_shouldSupportOnlyAvailable() {
        when(queryService.getEvents(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(List.of());

        List<EventShortDto> result = eventService.getEvents(
                null, null, null, null, null,
                0, 10, EventSort.EVENT_DATE, true, TEST_IP
        );

        assertTrue(result.isEmpty());

        verify(queryService).getEvents(
                any(Specification.class),
                any(Pageable.class)
        );
    }

    @Test
    void getEvents_shouldUseDefaultDateRangeWhenDatesAreMissing() {
        when(queryService.getEvents(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(List.of());

        List<EventShortDto> result = eventService.getEvents(
                null, null, null, null, null,
                0, 10, EventSort.EVENT_DATE, false, TEST_IP
        );

        assertTrue(result.isEmpty());

        verify(queryService).getEvents(
                any(Specification.class),
                any(Pageable.class)
        );
    }

    @Test
    void getEvent_shouldUseValidStatsRangeWhenPublishedOnIsInFuture() {
        EventFullDto event = mock(EventFullDto.class);

        when(queryService.getEvent(1L)).thenReturn(event);

        eventService.getEvent(1L, TEST_IP);

        verify(statsClient).getStats(
                eq(STATS_START),
                argThat(end -> end.isAfter(STATS_START)),
                eq(List.of("/events/1")),
                eq(true)
        );
    }

    private EventShortDto shortDto(Long id) {
        EventShortDto dto = mock(EventShortDto.class);
        when(dto.id()).thenReturn(id);
        return dto;
    }

    private ViewStats viewStats(Long eventId, long hits) {
        ViewStats stats = new ViewStats();
        stats.setApp("ewm-main-service");
        stats.setUri("/events/" + eventId);
        stats.setHits(hits);
        return stats;
    }
}
