package ru.practicum.event.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PublicEventQueryService {

    private final EventRepository eventRepository;
    private final ParticipationRequestRepository requestRepository;
    private final EventMapper eventMapper;

    @Transactional(readOnly = true)
    public EventFullDto getEvent(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .filter(e -> e.getState() == EventState.PUBLISHED)
                .orElseThrow(() -> new NotFoundException(
                        "Published event with id=" + eventId + " was not found"
                ));

        long confirmedRequests = requestRepository.countByEventIdAndStatus(
                eventId, RequestStatus.CONFIRMED
        );

        return eventMapper.toFullDto(event, confirmedRequests, 0L);
    }

    @Transactional(readOnly = true)
    public List<EventShortDto> getEvents(
            Specification<Event> specification,
            Pageable pageable
    ) {
        return eventRepository.findAll(specification, pageable)
                .getContent()
                .stream()
                .map(event -> eventMapper.toShortDto(event, 0L, 0L))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Long> getEventIds(Specification<Event> specification) {
        return eventRepository.findIds(specification);
    }

    @Transactional(readOnly = true)
    public List<EventShortDto> getEventsByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        Map<Long, EventShortDto> eventsById = eventRepository
                .findAllByIdWithDetails(ids)
                .stream()
                .map(event -> eventMapper.toShortDto(event, 0L, 0L))
                .collect(Collectors.toMap(EventShortDto::id, Function.identity()));

        return ids.stream()
                .map(eventsById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}
