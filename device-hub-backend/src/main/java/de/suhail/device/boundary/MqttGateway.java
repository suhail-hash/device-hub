package de.suhail.device.boundary;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;
import de.suhail.device.boundary.dto.MeasurementMessage;
import de.suhail.device.boundary.dto.StatusMessage;
import de.suhail.device.control.DeviceRegistry;
import de.suhail.device.entity.Device;
import io.quarkus.logging.Log;
import io.smallrye.reactive.messaging.mqtt.ReceivingMqttMessageMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Incoming;

@ApplicationScoped
public class MqttGateway {

    @Inject
    DeviceRegistry registry;

    @Inject
    ObjectMapper objectMapper;

    @Incoming("measurements")
    public void onMeasurement(byte[] payload, ReceivingMqttMessageMetadata metadata) {
        String deviceId = deviceIdFrom(metadata.getTopic());
        try {
            MeasurementMessage message = objectMapper.readValue(payload, MeasurementMessage.class);
            if (message.value() == null) {
                Log.warnf("Measurement from %s has no value", deviceId);
                return;
            }
            Device updated = registry.measurementReceived(deviceId, message.value());
            Log.infof("Updated: %s", updated);
        } catch (JacksonException e) {
            Log.warnf("Invalid measurement JSON from %s", deviceId);
        }
    }

    @Incoming("statuses")
    public void onStatus(byte[] payload, ReceivingMqttMessageMetadata metadata) {
        String deviceId = deviceIdFrom(metadata.getTopic());
        try {
            StatusMessage message = objectMapper.readValue(payload, StatusMessage.class);
            if (message.online() == null) {
                Log.warnf("Status from %s has no online field", deviceId);
                return;
            }
            Device updated = registry.statusReceived(deviceId, message.online(), message.intervalSeconds());
            Log.infof("Updated: %s", updated); 
        } catch (JacksonException e) {
            Log.warnf("Invalid status JSON from %s", deviceId);
        }
    }

    private String deviceIdFrom(String topic) {
        return topic.split("/")[1];
    }
}