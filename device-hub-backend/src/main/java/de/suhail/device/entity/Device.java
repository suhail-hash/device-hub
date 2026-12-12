package de.suhail.device.entity;

import java.time.Instant;

public record Device(
        String id,
        boolean online,
        Double lastValue,
        Instant lastSeen,
        Integer intervalSeconds) {

    public static Device unknown(String id) {
        return new Device(id, false, null, null, null);
    }

    public Device withMeasurement(double value, Instant at) {
        return new Device(id, online, value, at, intervalSeconds);
    }

    public Device withStatus(boolean online, Integer newInterval, Instant at) {
        Integer interval = (newInterval != null) ? newInterval : intervalSeconds;
        return new Device(id, online, lastValue, at, interval);
    }
}
