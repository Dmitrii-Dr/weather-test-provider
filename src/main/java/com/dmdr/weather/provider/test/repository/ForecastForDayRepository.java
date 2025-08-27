package com.dmdr.weather.provider.test.repository;

import com.dmdr.weather.provider.test.model.ForecastForDayRecord;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ForecastForDayRepository {

    @Inject
    EntityManager em;

    public Optional<ForecastForDayRecord> findLatest(String location, LocalDate targetDate) {
        try {
            ForecastForDayRecord rec = em.createQuery("select f from ForecastForDayRecord f where f.location = :loc and f.targetDate = :td order by f.createdAt desc", ForecastForDayRecord.class)
                .setParameter("loc", location)
                .setParameter("td", targetDate)
                .setMaxResults(1)
                .getSingleResult();
            return Optional.of(rec);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    @Transactional
    public ForecastForDayRecord persist(ForecastForDayRecord record) {
        if (record.getId() == null) record.setId(UUID.randomUUID());
        em.persist(record);
        return record;
    }
}
