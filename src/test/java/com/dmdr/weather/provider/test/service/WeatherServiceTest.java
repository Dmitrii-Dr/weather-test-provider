package com.dmdr.weather.provider.test.service;

import com.dmdr.weather.provider.test.model.WeatherRecord;
import com.dmdr.weather.provider.test.repository.WeatherRecordRepository;
import com.dmdr.weather.provider.test.random.RandomProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.anyDouble;

@ExtendWith(MockitoExtension.class)
class WeatherServiceTest {

    @Mock
    WeatherRecordRepository repository;

    @Mock
    RandomProvider randomProvider;

    @InjectMocks
    WeatherService service; // Will have null config values -> rely on defaults from annotations; acceptable for unit scope

    private OffsetDateTime baseHour;

    @BeforeEach
    void setup() {
        baseHour = OffsetDateTime.of(2025,3,10,9,0,0,0, ZoneOffset.UTC);
    }

    @Test
    void returnsExistingRecordIfPresent() {
        WeatherRecord existing = WeatherRecord.builder()
            .id(UUID.randomUUID())
            .location("london")
            .localDateTime(baseHour)
            .value(BigDecimal.valueOf(10))
            .build();
        when(repository.findByLocationAndHour("london", baseHour)).thenReturn(Optional.of(existing));

        WeatherRecord result = service.getOrGenerateForDatetime("london", "2025-03-10T09:34:00");
        assertThat(result).isSameAs(existing);
        verify(repository, never()).persistUnique(any());
    }

    @Test
    void generatesAndPersistsWhenMissing() {
        when(repository.findByLocationAndHour("london", baseHour)).thenReturn(Optional.empty());
        when(repository.findDayRecords(eq("london"), any(), any())).thenReturn(List.of());
        when(repository.persistUnique(any())).thenAnswer(inv -> inv.getArgument(0));
        when(randomProvider.nextDouble(anyDouble(), anyDouble())).thenReturn(5.0); // only needed here

        WeatherRecord result = service.getOrGenerateForDatetime("london", "2025-03-10T09:15:00");
        assertThat(result.getLocalDateTime()).isEqualTo(baseHour);
        verify(repository).persistUnique(any());
        verify(randomProvider, atLeastOnce()).nextDouble(anyDouble(), anyDouble());
    }

    @Test
    void rejectsFutureHour() {
        OffsetDateTime future = OffsetDateTime.now(ZoneOffset.UTC).plusHours(2);
        assertThatThrownBy(() -> service.getOrGenerateForDatetime("london", future.toLocalDateTime().toString()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("future");
    }
}
