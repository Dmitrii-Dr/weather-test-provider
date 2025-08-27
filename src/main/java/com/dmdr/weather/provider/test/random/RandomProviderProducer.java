package com.dmdr.weather.provider.test.random;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

@ApplicationScoped
public class RandomProviderProducer {

    @ConfigProperty(name = "app.random.seed")
    Optional<String> seedValue; // Optional avoids resolution failure

    @Produces
    @ApplicationScoped
    RandomProvider produce() {
        if (seedValue.isPresent()) {
            String raw = seedValue.get().trim();
            if (!raw.isBlank()) {
                try {
                    long seed = Long.parseLong(raw);
                    Random seeded = new Random(seed);
                    return (min, max) -> min + seeded.nextDouble() * (max - min);
                } catch (NumberFormatException ignored) {
                    // Fallback to non-deterministic if invalid number
                }
            }
        }
        return (min, max) -> ThreadLocalRandom.current().nextDouble(min, max);
    }
}
