package de.suhail.device.entity;

public record LastCommand(String commandId, int requestedInterval, CommandStatus status) {

    public static LastCommand sent(String commandId, int requestedInterval) {
        return new LastCommand(commandId, requestedInterval, CommandStatus.PENDING);
    }

    public LastCommand withStatus(CommandStatus newStatus) {
        return new LastCommand(commandId, requestedInterval, newStatus);
    }
}
