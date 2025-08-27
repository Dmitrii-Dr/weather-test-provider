package com.dmdr.weather.provider.test.repository;

import com.dmdr.weather.provider.test.model.WeatherRecord;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;

@ApplicationScoped
public class WeatherRecordRepository {

    @Inject
    EntityManager em;

    public Optional<WeatherRecord> findById(UUID id) {
        return Optional.ofNullable(em.find(WeatherRecord.class, id));
    }

    public Optional<WeatherRecord> findByLocationAndHour(String location, OffsetDateTime hourStart) {
        return em.createQuery("""
                select w from WeatherRecord w
                where w.location = :loc and w.localDateTime = :ldt
                """, WeatherRecord.class)
            .setParameter("loc", location)
            .setParameter("ldt", hourStart)
            .getResultStream()
            .findFirst();
    }

    public List<WeatherRecord> findDayRecords(String location, OffsetDateTime dayStart, OffsetDateTime dayEnd) {
        return em.createQuery("""
                select w from WeatherRecord w
                where w.location = :loc
                  and w.localDateTime >= :start and w.localDateTime < :end
                order by w.localDateTime
                """, WeatherRecord.class)
            .setParameter("loc", location)
            .setParameter("start", dayStart)
            .setParameter("end", dayEnd)
            .getResultList();
    }

    @Transactional
    public WeatherRecord persistUnique(WeatherRecord record) {
        try {
            em.persist(record);
            em.flush();
            return record;
        } catch (PersistenceException pe) {
            if (isUniqueViolation(pe)) {
                return findByLocationAndHour(record.getLocation(), record.getLocalDateTime())
                    .orElseThrow(() -> pe);
            }
            throw pe;
        }
    }

    private boolean isUniqueViolation(Throwable t) {
        while (t != null) {
            if (t instanceof ConstraintViolationException cve
                && cve.getConstraintName() != null
                && cve.getConstraintName().contains("uk_location_localdatetime")) {
                return true;
            }
            t = t.getCause();
        }
        return false;
    }
}
