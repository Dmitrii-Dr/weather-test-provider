package com.dmdr.weather.provider.test.resource;

import com.dmdr.weather.provider.test.api.WeatherResponse;
import com.dmdr.weather.provider.test.model.WeatherRecord;
import com.dmdr.weather.provider.test.service.WeatherService;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WeatherResourceTest {

    @Mock
    WeatherService service;

    @InjectMocks
    WeatherResource resource;

    WeatherRecord sample;

    @BeforeEach
    void init() {
        sample = WeatherRecord.builder()
            .id(UUID.randomUUID())
            .location("London")
            .localDateTime(OffsetDateTime.of(2025,3,10,9,0,0,0, ZoneOffset.UTC))
            .value(BigDecimal.valueOf(12.34))
            .build();
    }

    @Test
    void currentOk() {
        when(service.getOrGenerateCurrent("London")).thenReturn(sample);
        Response r = resource.current("London");
        assertThat(r.getStatus()).isEqualTo(200);
        WeatherResponse body = (WeatherResponse) r.getEntity();
        assertThat(body.location()).isEqualTo("London");
    }

    @Test
    void currentMissingLocation() {
        Response r = resource.current(null);
        assertThat(r.getStatus()).isEqualTo(400);
    }
}
