package com.dmdr.weather.provider.test.api;

import com.dmdr.weather.provider.test.model.WeatherRecord;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record WeatherResponse(
        @JsonProperty("location") String location,
        @JsonProperty("value") BigDecimal value,
        @JsonProperty("localDateTime") @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mmXXX") OffsetDateTime localDateTime
) {
    public static WeatherResponse fromEntity(WeatherRecord r) {
        return new WeatherResponse(r.getLocation(), r.getValue(), r.getLocalDateTime());
    }
}
