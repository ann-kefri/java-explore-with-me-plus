package ru.practicum.event.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;
import ru.practicum.event.model.Event;

import java.util.List;

public class EventIdRepositoryImpl implements EventIdRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Long> findIds(Specification<Event> specification) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Event> root = query.from(Event.class);

        Predicate predicate = specification.toPredicate(root, query, cb);

        query.select(root.get("id"));

        if (predicate != null) {
            query.where(predicate);
        }

        return entityManager.createQuery(query).getResultList();
    }
}
