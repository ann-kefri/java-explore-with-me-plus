package ru.practicum.event.repository;

import org.springframework.data.jpa.domain.Specification;
import ru.practicum.event.model.Event;

import java.util.List;

public interface EventIdRepository {

    List<Long> findIds(Specification<Event> specification);
}
