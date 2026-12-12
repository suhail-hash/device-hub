package de.suhail.device.control;

import io.smallrye.reactive.messaging.annotations.Broadcast;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.OnOverflow;

import de.suhail.device.entity.Device;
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

    public Device statusReceived(String deviceId, boolean online, Integer intervalSeconds) {
        Device updated = devices.compute(deviceId,
                (id, current) -> existingOrNew(id, current).withStatus(online, intervalSeconds, Instant.now()));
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
}
