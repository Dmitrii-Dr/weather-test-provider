package com.dmdr.weather.provider.test.service;

import com.dmdr.weather.provider.test.model.WeatherRecord;
import com.dmdr.weather.provider.test.repository.WeatherRecordRepository;
import com.dmdr.weather.provider.test.repository.ForecastForDayRepository;
import com.dmdr.weather.provider.test.model.ForecastForDayRecord;
import com.dmdr.weather.provider.test.model.ForecastHourRecord;
import com.dmdr.weather.provider.test.random.RandomProvider;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class WeatherService {

    private static final Logger LOG = Logger.getLogger(WeatherService.class);

    @ConfigProperty(name = "app.generation.day-offset", defaultValue = "3.0")
    double dayOffset;
    @ConfigProperty(name = "app.generation.max-hourly-delta", defaultValue = "4.0")
    double maxHourlyDelta;
    @ConfigProperty(name = "app.generation.hourly-random-range", defaultValue = "1.5")
    double hourlyRandomRange;

    @Inject
    WeatherRecordRepository repository;
    @Inject
    RandomProvider randomProvider;
    @Inject
    ForecastForDayRepository forecastRepository;

    public WeatherRecord getOrGenerateCurrent(String location) {
        ZoneId zone = resolveZone(location);
        OffsetDateTime nowLocal = OffsetDateTime.now(zone);
        OffsetDateTime hourStart = normalizeHour(nowLocal);
        if (hourStart.isAfter(nowLocal)) hourStart = hourStart.minusHours(1);
        
        // Attempt to load today's forecast and hour value
        WeatherRecord result;
        try {
            var forecastOpt = forecastRepository.findLatest(location, hourStart.toLocalDate());
            if (forecastOpt.isPresent() && forecastOpt.get().getCreatedAt().toLocalDate().equals(hourStart.toLocalDate())) {
                ForecastForDayRecord frc = forecastOpt.get();
                int h = hourStart.getHour();
                ForecastHourRecord hourRec = frc.getHours().stream().filter(x -> x.getHourOfDay() == h).findFirst().orElse(null);
                if (hourRec != null) {
                    return getOrGenerateWithForecast(location, hourStart, hourRec.getValue().doubleValue());
                }
            }
        } catch (Exception e) {
            // Fallback silently on any forecast issues
        }
        result = getOrGenerate(location, hourStart);
        return result;
    }

    private WeatherRecord getOrGenerateWithForecast(String location, OffsetDateTime hourStart, double forecastValue) {
        Optional<WeatherRecord> existing = repository.findByLocationAndHour(location, hourStart);
        if (existing.isPresent()) return existing.get();

        OffsetDateTime dayStart = hourStart.toLocalDate().atStartOfDay(hourStart.getOffset()).toOffsetDateTime();
        OffsetDateTime dayEnd = dayStart.plusDays(1);
        List<WeatherRecord> dayRecords = repository.findDayRecords(location, dayStart, dayEnd);
        BigDecimal value = generateValueUsingForecast(hourStart, dayRecords, forecastValue);
        WeatherRecord rec = WeatherRecord.builder()
            .location(location)
            .localDateTime(hourStart)
            .value(value)
            .build();
        WeatherRecord persisted = repository.persistUnique(rec);
        LOG.debugf("Generated weather (forecast-based): loc=%s hour=%s value=%s forecast=%s anchors=%d", location, hourStart, value, forecastValue, dayRecords.size());
        return persisted;
    }

    public WeatherRecord getOrGenerateForDatetime(String location, String datetime) {
        if (location == null || location.isBlank()) throw new IllegalArgumentException("Missing location");
        if (datetime == null || datetime.isBlank()) throw new IllegalArgumentException("Missing datetime");
        location = location.trim();
        OffsetDateTime parsed;
        try {
            // Accept either with offset or treat as local UTC
            if (datetime.endsWith("Z")) {
                parsed = OffsetDateTime.parse(datetime);
            } else {
                parsed = LocalDateTime.parse(datetime).atOffset(ZoneOffset.UTC);
            }
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid datetime format");
        }
        ZoneId zone = resolveZone(location);
        OffsetDateTime nowLocal = OffsetDateTime.now(zone);
        OffsetDateTime localTarget = parsed.atZoneSameInstant(zone).toOffsetDateTime();
        if (localTarget.isAfter(nowLocal)) {
            throw new IllegalArgumentException("Requested datetime is in the future");
        }
        OffsetDateTime hourStart = normalizeHour(localTarget);
        return getOrGenerate(location, hourStart);
    }

    private WeatherRecord getOrGenerate(String location, OffsetDateTime hourStart) {
        Optional<WeatherRecord> existing = repository.findByLocationAndHour(location, hourStart);
        if (existing.isPresent()) return existing.get();

        OffsetDateTime dayStart = hourStart.toLocalDate().atStartOfDay(hourStart.getOffset()).toOffsetDateTime();
        OffsetDateTime dayEnd = dayStart.plusDays(1);
        List<WeatherRecord> dayRecords = repository.findDayRecords(location, dayStart, dayEnd);
        BigDecimal value = generateValue(hourStart, dayRecords);
        WeatherRecord rec = WeatherRecord.builder()
            .location(location)
            .localDateTime(hourStart)
            .value(value)
            .build();
        WeatherRecord persisted = repository.persistUnique(rec);
        LOG.debugf("Generated weather: loc=%s hour=%s value=%s anchors=%d", location, hourStart, value, dayRecords.size());
        return persisted;
    }

    private BigDecimal generateValue(OffsetDateTime targetHour, List<WeatherRecord> anchors) {
        double base;
        if (anchors.isEmpty()) {
            base = seasonalBase(targetHour) + randomProvider.nextDouble(-hourlyRandomRange, hourlyRandomRange);
        } else {
            WeatherRecord nearest = anchors.stream().min((a,b) -> Long.compare(
                Math.abs(Duration.between(a.getLocalDateTime(), targetHour).toMinutes()),
                Math.abs(Duration.between(b.getLocalDateTime(), targetHour).toMinutes())
            )).orElseThrow();
            double drift = randomProvider.nextDouble(-Math.min(hourlyRandomRange, maxHourlyDelta), Math.min(hourlyRandomRange, maxHourlyDelta));
            base = nearest.getValue().doubleValue() + drift;
            base = clamp(base, nearest.getValue().doubleValue());
        }
        if (isDaytime(targetHour)) base += dayOffset/2.0;
        return BigDecimal.valueOf(base).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal generateValueUsingForecast(OffsetDateTime targetHour, List<WeatherRecord> anchors, double forecastVal) {
        double minF = forecastVal * 0.7;
        double maxF = forecastVal * 1.3;
        double candidate = randomProvider.nextDouble(minF, maxF);
        if (!anchors.isEmpty()) {
            WeatherRecord nearest = anchors.stream().min((a,b) -> Long.compare(
                Math.abs(Duration.between(a.getLocalDateTime(), targetHour).toMinutes()),
                Math.abs(Duration.between(b.getLocalDateTime(), targetHour).toMinutes())
            )).orElse(null);
            if (nearest != null) {
                double clamped = clamp(candidate, nearest.getValue().doubleValue());
                // ensure still within forecast bounds
                candidate = Math.max(minF, Math.min(maxF, clamped));
            }
        }
        if (isDaytime(targetHour)) candidate += dayOffset/2.0; // preserve daytime bias
        return BigDecimal.valueOf(candidate).setScale(2, RoundingMode.HALF_UP);
    }

    private double seasonalBase(OffsetDateTime dt) {
        int m = dt.getMonthValue();
        double season;
        if (m == 12 || m <= 2) season = 2; else if (m >= 6 && m <= 8) season = 22; else if (m < 6) season = 12; else season = 10;
        double diurnal = isDaytime(dt) ? dayOffset : 0;
        double wave = 3 * Math.sin((dt.getHour()/24.0)*2*Math.PI - Math.PI/2) + 3; // adds variability across day
        return season + diurnal + wave;
    }

    private boolean isDaytime(OffsetDateTime dt) { int h = dt.getHour(); return h >= 6 && h < 18; }
    private double clamp(double candidate, double anchor) { double diff = candidate - anchor; if (Math.abs(diff) > maxHourlyDelta) return anchor + Math.copySign(maxHourlyDelta, diff); return candidate; }
    private OffsetDateTime normalizeHour(OffsetDateTime dt) { return dt.withMinute(0).withSecond(0).withNano(0); }
    private ZoneId resolveZone(String location) { return switch (location.toLowerCase()) { case "london" -> ZoneId.of("Europe/London"); case "new_york", "newyork", "nyc" -> ZoneId.of("America/New_York"); default -> ZoneOffset.UTC; }; }
}
