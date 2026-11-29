package ru.practicum.event.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.jpa.domain.Specification;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.practicum.category.model.Category;
import ru.practicum.event.model.Event;
import ru.practicum.event.model.EventState;
import ru.practicum.request.model.ParticipationRequest;
import ru.practicum.request.model.RequestStatus;
import ru.practicum.user.model.User;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EventSpecificationsTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.1");

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EventRepository eventRepository;

    @Test
    void onlyAvailable_shouldExcludeEventsWithoutFreePlaces() {
        Category category = new Category();
        category.setName("Концерты");
        entityManager.persist(category);

        User initiator = createUser("Organizer", "organizer@test.local");

        Event available = createEvent(category, initiator, "Available", 5);
        Event full = createEvent(category, initiator, "Full", 2);
        Event unlimited = createEvent(category, initiator, "Unlimited", 0);
        Event pendingOnly = createEvent(category, initiator, "Pending", 1);

        createRequests(available, 3, RequestStatus.CONFIRMED);
        createRequests(full, 2, RequestStatus.CONFIRMED);
        createRequests(unlimited, 10, RequestStatus.CONFIRMED);
        createRequests(pendingOnly, 1, RequestStatus.PENDING);

        entityManager.flush();
        entityManager.clear();

        Specification<Event> specification =
                EventSpecifications.onlyAvailable(true);

        List<Long> actualIds = eventRepository.findAll(specification)
                .stream()
                .map(Event::getId)
                .sorted()
                .toList();

        List<Long> expectedIds = List.of(
                available.getId(),
                unlimited.getId(),
                pendingOnly.getId()
        ).stream().sorted().toList();

        assertEquals(expectedIds, actualIds);

        assertEquals(
                4,
                eventRepository.findAll(
                        EventSpecifications.onlyAvailable(false)
                ).size()
        );
    }

    @Test
    void findIds_shouldApplyPublishedSpecification() {
        Specification<Event> specification =
                EventSpecifications.published();

        List<Long> ids = eventRepository.findIds(specification);

        assertEquals(
                eventRepository.findAll(specification)
                        .stream()
                        .map(Event::getId)
                        .sorted()
                        .toList(),
                ids.stream().sorted().toList()
        );
    }

    @Test
    void findIds_shouldApplyOnlyAvailableSpecification() {
        Specification<Event> specification = Specification
                .where(EventSpecifications.published())
                .and(EventSpecifications.onlyAvailable(true));

        List<Long> ids = eventRepository.findIds(specification);

        List<Long> expected = eventRepository.findAll(specification)
                .stream()
                .map(Event::getId)
                .sorted()
                .toList();

        assertEquals(expected, ids.stream().sorted().toList());
    }

    private User createUser(String name, String email) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        entityManager.persist(user);
        return user;
    }

    private Event createEvent(
            Category category,
            User initiator,
            String title,
            int participantLimit
    ) {
        Event event = new Event();
        event.setTitle(title);
        event.setAnnotation("Test annotation");
        event.setDescription("Test description");
        event.setCategory(category);
        event.setInitiator(initiator);
        event.setEventDate(LocalDateTime.now().plusDays(7));
        event.setCreatedOn(LocalDateTime.now());
        event.setPublishedOn(LocalDateTime.now());
        event.setParticipantLimit(participantLimit);
        event.setState(EventState.PUBLISHED);

        entityManager.persist(event);
        return event;
    }

    private void createRequests(
            Event event,
            int count,
            RequestStatus status
    ) {
        for (int i = 0; i < count; i++) {
            User requester = createUser(
                    "Requester " + event.getId() + "-" + i,
                    "requester" + event.getId() + "-" + i + "@test.local"
            );

            ParticipationRequest request = new ParticipationRequest();
            request.setEvent(event);
            request.setRequester(requester);
            request.setCreated(LocalDateTime.now());
            request.setStatus(status);

            entityManager.persist(request);
        }
    }
}
