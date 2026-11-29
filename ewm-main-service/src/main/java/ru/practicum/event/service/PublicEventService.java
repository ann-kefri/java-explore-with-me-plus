package ru.practicum.event.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import ru.practicum.common.OffsetPageRequest;
import ru.practicum.event.dto.EventFullDto;
import ru.practicum.event.dto.EventShortDto;
import ru.practicum.event.model.Event;
import ru.practicum.event.model.EventSort;
import ru.practicum.event.repository.EventSpecifications;
import ru.practicum.stats.client.StatsClient;
import ru.practicum.stats.dto.EndpointHit;
import ru.practicum.stats.dto.ViewStats;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PublicEventService {

    private static final LocalDateTime STATS_START =
            LocalDateTime.of(2000, 1, 1, 0, 0);

    private final PublicEventQueryService queryService;
    private final StatsClient statsClient;

    public EventFullDto getEvent(Long eventId, String ip) {
        EventFullDto event = queryService.getEvent(eventId);

        registerHit("/events/" + eventId, ip);

        long views = getViewsByIds(List.of(eventId))
                .getOrDefault("/events/" + eventId, 0L);

        return event.withViews(views);
    }

    public List<EventShortDto> getEvents(
            String text,
            List<Long> categories,
            Boolean paid,
            LocalDateTime rangeStart,
            LocalDateTime rangeEnd,
            int from,
            int size,
            EventSort sort,
            boolean onlyAvailable,
            String ip
    ) {
        if (from < 0 || size < 1) {
            throw new IllegalArgumentException(
                    "Pagination parameters must satisfy from >= 0 and size > 0"
            );
        }

        if (rangeStart != null && rangeEnd != null
            && rangeStart.isAfter(rangeEnd)) {
            throw new IllegalArgumentException(
                    "Range start must not be after range end"
            );
        }

        LocalDateTime effectiveRangeStart = rangeStart;

        if (rangeStart == null && rangeEnd == null) {
            effectiveRangeStart = LocalDateTime.now();
        }

        Specification<Event> spec = Specification
                .where(EventSpecifications.published())
                .and(EventSpecifications.byText(text))
                .and(EventSpecifications.byCategories(categories))
                .and(EventSpecifications.byPaid(paid))
                .and(EventSpecifications.after(effectiveRangeStart))
                .and(EventSpecifications.before(rangeEnd))
                .and(EventSpecifications.onlyAvailable(onlyAvailable));

        registerHit("/events", ip);

        if (sort == EventSort.VIEWS) {
            List<Long> ids = queryService.getEventIds(spec);

            Map<String, Long> viewsByUri = getViewsByIds(ids);

            List<Long> pageIds = ids.stream()
                    .sorted(
                            Comparator
                                    .comparingLong((Long id) ->
                                            viewsByUri.getOrDefault(
                                                    "/events/" + id, 0L
                                            )
                                    )
                                    .reversed()
                                    .thenComparingLong(Long::longValue)
                    )
                    .skip(from)
                    .limit(size)
                    .toList();

            return queryService.getEventsByIds(pageIds)
                    .stream()
                    .map(event -> event.withViews(
                            viewsByUri.getOrDefault(
                                    "/events/" + event.id(), 0L
                            )
                    ))
                    .toList();
        }

        Sort sorting = Sort.by(
                Sort.Order.asc("eventDate"),
                Sort.Order.asc("id")
        );

        Pageable pageable = new OffsetPageRequest(from, size, sorting);

        List<EventShortDto> events = queryService.getEvents(spec, pageable);

        Map<String, Long> viewsByUri = getViewsByIds(
                events.stream().map(EventShortDto::id).toList()
        );

        return events.stream()
                .map(event -> event.withViews(
                        viewsByUri.getOrDefault(
                                "/events/" + event.id(), 0L
                        )
                ))
                .toList();
    }

    private void registerHit(String uri, String ip) {
        statsClient.hit(EndpointHit.builder()
                .app("ewm-main-service")
                .uri(uri)
                .ip(ip)
                .timestamp(LocalDateTime.now())
                .build());
    }

    private Map<String, Long> getViewsByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }

        List<String> uris = ids.stream()
                .map(id -> "/events/" + id)
                .toList();

        return statsClient.getStats(
                        STATS_START,
                        LocalDateTime.now(),
                        uris,
                        true
                )
                .stream()
                .collect(Collectors.toMap(
                        ViewStats::getUri,
                        ViewStats::getHits,
                        Long::sum
                ));
    }
}
