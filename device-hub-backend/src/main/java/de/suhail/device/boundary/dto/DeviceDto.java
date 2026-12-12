package de.suhail.device.boundary.dto;

import de.suhail.device.entity.Device;

import java.time.Instant;

public record DeviceDto(String id, boolean online, Double lastValue, Instant lastSeen, Integer intervalSeconds, LastCommandDto lastCommand) {

    public static DeviceDto from(Device device) {
        return new DeviceDto(device.id(), device.online(), device.lastValue(), device.lastSeen(), device.intervalSeconds(), LastCommandDto.from(device.lastCommand()));
    }
}