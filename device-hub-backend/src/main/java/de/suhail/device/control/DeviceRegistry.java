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
import java.util.HashMap;

@ApplicationScoped
public class DeviceRegistry {

    private final Map<String, Device> devices = new HashMap<>();

    @Inject
    @Channel("device-updates")
    @Broadcast
    @OnOverflow(OnOverflow.Strategy.DROP)
    Emitter<Device> updates;

    public synchronized Device measurementReceived(String deviceId, double value) {
        Device device = getOrCreate(deviceId);
        Device updated = device.withMeasurement(value, Instant.now());
        save(updated);
        return updated;
    }

    public synchronized Device statusReceived(String deviceId, boolean online, Integer intervalSeconds, boolean replayed) {
        Instant seenAt = replayed ? null : Instant.now();
        Device device = getOrCreate(deviceId);
        Device updated = device.withStatus(online, intervalSeconds, seenAt);
        save(updated);
        return updated;
    }

    public synchronized Device commandSent(String deviceId, String commandId, int requestedInterval) {
        Device device = getOrCreate(deviceId);
        Device updated = device.withLastCommand(LastCommand.sent(commandId, requestedInterval));
        save(updated);
        return updated;
    }

    public synchronized Device ackReceived(String deviceId, String commandId, CommandStatus result) {
        Device device = getOrCreate(deviceId);
        LastCommand command = device.lastCommand();
        if (command == null || !command.commandId().equals(commandId)) {
            return device;
        }
        Device updated = device.withLastCommand(command.withStatus(result));
        save(updated);
        return updated;
    }

    public synchronized List<Device> all() {
        return List.copyOf(devices.values());
    }

    public synchronized Optional<Device> find(String deviceId) {
        return Optional.ofNullable(devices.get(deviceId));
    }

    private Device getOrCreate(String deviceId) {
        Device device = devices.get(deviceId);
        if (device == null) {
            device = Device.unknown(deviceId);
        }
        return device;
    }

    private void save(Device device) {
        devices.put(device.id(), device);
        updates.send(device);
    }
}