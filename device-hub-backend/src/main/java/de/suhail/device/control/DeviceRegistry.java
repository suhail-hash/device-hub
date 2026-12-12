package de.suhail.device.control;

import io.smallrye.reactive.messaging.annotations.Broadcast;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.OnOverflow;

import de.suhail.device.entity.CommandStatus;
import de.suhail.device.entity.Device;
import de.suhail.device.entity.LastCommand;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class DeviceRegistry {

    @Inject
    @Channel("device-updates")
    @Broadcast
    @OnOverflow(OnOverflow.Strategy.DROP)
    Emitter<Device> updates;

    private final Map<String, Device> devices = new ConcurrentHashMap<>();

    public Device measurementReceived(String deviceId, double value) {
        Device updated = devices.compute(deviceId,
                (id, current) -> existingOrNew(id, current).withMeasurement(value, Instant.now()));
        updates.send(updated);
        return updated;
    }

    public Device statusReceived(String deviceId, boolean online, Integer intervalSeconds, boolean replayed) {
        Instant seenAt = replayed ? null : Instant.now();
        Device updated = devices.compute(deviceId,
                (id, current) -> existingOrNew(id, current).withStatus(online, intervalSeconds, seenAt));
        updates.send(updated);
        return updated;
    }

    private Device existingOrNew(String id, Device current) {
        if (current != null) {
            return current;
        }
        return Device.unknown(id);
    }

    public List<Device> all() {
        return List.copyOf(devices.values());
    }

    public Optional<Device> find(String deviceId) {
        return Optional.ofNullable(devices.get(deviceId));
    }

    public Device commandSent(String deviceId, String commandId, int requestedInterval) {
        Device updated = devices.compute(deviceId,
                (id, current) -> existingOrNew(id, current)
                        .withLastCommand(LastCommand.sent(commandId, requestedInterval)));
        updates.send(updated);
        return updated;
    }

    public Device ackReceived(String deviceId, String commandId, CommandStatus result) {
        Device updated = devices.compute(deviceId,
                (id, current) -> applyAck(existingOrNew(id, current), commandId, result));
        updates.send(updated);
        return updated;
    }

    private Device applyAck(Device device, String commandId, CommandStatus result) {
        LastCommand command = device.lastCommand();
        if (command == null || !command.commandId().equals(commandId)) {
            return device;
        }
        return device.withLastCommand(command.withStatus(result));
    }
}
