package com.dmdr.weather.provider.test.service;

import com.dmdr.weather.provider.test.model.ForecastForDayRecord;
import com.dmdr.weather.provider.test.model.ForecastHourRecord;
import com.dmdr.weather.provider.test.repository.ForecastForDayRepository;
import com.dmdr.weather.provider.test.random.RandomProvider;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.UUID;

@ApplicationScoped
public class ForecastService {
    private static final Logger LOG = Logger.getLogger(ForecastService.class);

    @ConfigProperty(name = "app.generation.day-offset", defaultValue = "3.0")
    double dayOffset;
    @ConfigProperty(name = "app.generation.hourly-random-range", defaultValue = "1.5")
    double hourlyRandomRange;

    @Inject
    ForecastForDayRepository repository;
    @Inject
    RandomProvider randomProvider;

    public ForecastForDayRecord getForecastForDay(String location, String dateStr) {
        if (location == null || location.isBlank()) throw new IllegalArgumentException("Missing location");
        if (dateStr == null || dateStr.isBlank()) throw new IllegalArgumentException("Missing date");
        location = location.trim();
        LocalDate targetDate;
        try {
            targetDate = LocalDate.parse(dateStr.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date format (expected YYYY-MM-DD)");
        }
        ZoneId zone = resolveZone(location);
        LocalDate today = LocalDate.now(zone);
        if (!targetDate.isAfter(today)) {
            throw new IllegalArgumentException("Forecast date must be in the future");
        }
        var existing = repository.findLatest(location, targetDate);
        if (existing.isPresent() && existing.get().getCreatedAt().toLocalDate().equals(today)) {
            return existing.get();
        }
        ForecastForDayRecord forecast = ForecastForDayRecord.builder()
            .location(location)
            .targetDate(targetDate)
            .createdAt(OffsetDateTime.now(zone))
            .build();
        for (int h = 0; h < 24; h++) {
            OffsetDateTime hour = targetDate.atTime(h, 0).atZone(zone).toOffsetDateTime();
            double val = seasonalBase(hour);
            val += randomProvider.nextDouble(-hourlyRandomRange, hourlyRandomRange);
            BigDecimal bd = BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP);
            forecast.addHour(ForecastHourRecord.builder()
                .id(UUID.randomUUID())
                .hourOfDay(h)
                .value(bd)
                .build());
        }
        repository.persist(forecast);
        LOG.debugf("Generated forecast: loc=%s date=%s", location, targetDate);
        return forecast;
    }

    private double seasonalBase(OffsetDateTime dt) {
        int m = dt.getMonthValue();
        double season;
        if (m == 12 || m <= 2) season = 2; else if (m >= 6 && m <= 8) season = 22; else if (m < 6) season = 12; else season = 10;
        double diurnal = isDaytime(dt) ? dayOffset : 0;
        double wave = 3 * Math.sin((dt.getHour()/24.0)*2*Math.PI - Math.PI/2) + 3;
        return season + diurnal + wave;
    }

    private boolean isDaytime(OffsetDateTime dt) { int h = dt.getHour(); return h >= 6 && h < 18; }
    private ZoneId resolveZone(String location) { return switch (location.toLowerCase()) { case "london" -> ZoneId.of("Europe/London"); case "new_york", "newyork", "nyc" -> ZoneId.of("America/New_York"); default -> ZoneOffset.UTC; }; }
}
