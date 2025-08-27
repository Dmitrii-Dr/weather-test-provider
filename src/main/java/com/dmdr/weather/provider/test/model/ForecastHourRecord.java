package com.dmdr.weather.provider.test.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "forecast_hour", indexes = {
    @Index(name = "idx_forecast_hour_parent", columnList = "forecast_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForecastHourRecord {
    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "forecast_id", nullable = false)
    private ForecastForDayRecord forecast;

    @Column(name = "hour_of_day", nullable = false)
    private int hourOfDay;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal value;
}
