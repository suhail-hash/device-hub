package de.suhail.device.entity;

import java.time.Instant;

public record Device(
        String id,
        boolean online,
        Double lastValue,
        Instant lastSeen) {
            
    public static Device unknown(String id) {
        return new Device(id, false, null, null);
    }

    public Device withMeasurement(double value, Instant at) {
        return new Device(id, online, value, at);
    }

    public Device withStatus(boolean online, Instant at) {
        return new Device(id, online, lastValue, at);
    }
}
