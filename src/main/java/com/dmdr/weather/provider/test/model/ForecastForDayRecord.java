package com.dmdr.weather.provider.test.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "forecast_for_day", indexes = {
    @Index(name = "idx_forecast_loc_date", columnList = "location,target_date")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForecastForDayRecord {
    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(nullable = false, length = 100)
    private String location;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "forecast", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("hourOfDay ASC")
    @Builder.Default
    private List<ForecastHourRecord> hours = new ArrayList<>();

    public void addHour(ForecastHourRecord h) {
        hours.add(h);
        h.setForecast(this);
    }
}
