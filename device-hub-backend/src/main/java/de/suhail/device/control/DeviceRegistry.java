package de.suhail.device.control;

import de.suhail.device.entity.Device;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class DeviceRegistry {

    private final Map<String, Device> devices = new ConcurrentHashMap<>();

    public Device measurementReceived(String deviceId, double value) {
        return devices.compute(deviceId,
                (id, current) -> existingOrNew(id, current).withMeasurement(value, Instant.now()));
    }

    public Device statusReceived(String deviceId, boolean online) {
        return devices.compute(deviceId,
                (id, current) -> existingOrNew(id, current).withStatus(online, Instant.now()));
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
