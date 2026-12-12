package de.suhail.device.boundary.dto;

import de.suhail.device.entity.LastCommand;

public record LastCommandDto(String commandId, int requestedInterval, String status) {

    public static LastCommandDto from(LastCommand command) {
        if (command == null) {
            return null;
        }
        return new LastCommandDto(command.commandId(), command.requestedInterval(), command.status().name());
    }
}
