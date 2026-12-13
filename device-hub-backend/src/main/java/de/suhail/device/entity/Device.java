package de.suhail.device.entity;

import java.time.Instant;

public record Device(
        String id,
        boolean online,
        Double lastValue,
        Instant lastSeen,
        Integer intervalSeconds,
        LastCommand lastCommand) {

    public static Device unknown(String id) { //first device message
        return new Device(id, false, null, null, null, null);
    }

    public Device withMeasurement(double value, Instant at) {
        return new Device(id, online, value, at, intervalSeconds, lastCommand);
    }

    public Device withStatus(boolean online, Integer newInterval, Instant at) {
        Integer interval = (newInterval != null) ? newInterval : intervalSeconds;
        Instant seen = (at != null) ? at : lastSeen;

        LastCommand command = lastCommand;
        if (!online && command != null && command.status() == CommandStatus.PENDING) {
            command = command.withStatus(CommandStatus.FAILED);
        }

        return new Device(id, online, lastValue, seen, interval, command);
    }

    public Device withLastCommand(LastCommand command) {
        return new Device(id, online, lastValue, lastSeen, intervalSeconds, command);
    }
}
