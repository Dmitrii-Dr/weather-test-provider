package com.dmdr.weather.provider.test.api;

import com.dmdr.weather.provider.test.model.ForecastForDayRecord;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record ForecastResponse(
    @JsonProperty("location") String location,
    @JsonProperty("targetDate") LocalDate targetDate,
    @JsonProperty("createdAt") OffsetDateTime createdAt,
    @JsonProperty("hours") List<HourValue> hours
) {
    public static ForecastResponse fromEntity(ForecastForDayRecord rec) {
        return new ForecastResponse(
            rec.getLocation(),
            rec.getTargetDate(),
            rec.getCreatedAt(),
            rec.getHours().stream().map(h -> new HourValue(h.getHourOfDay(), h.getValue().doubleValue())).toList()
        );
    }

    public record HourValue(@JsonProperty("hour") int hour, @JsonProperty("value") double value) {}
}
