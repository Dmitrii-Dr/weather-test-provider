package com.dmdr.weather.provider.test.random;

@FunctionalInterface
public interface RandomProvider {
    double nextDouble(double minInclusive, double maxExclusive);
}
