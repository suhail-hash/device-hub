package de.suhail.device.boundary;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;
import de.suhail.device.boundary.dto.AckMessage;
import de.suhail.device.boundary.dto.CommandMessage;
import de.suhail.device.boundary.dto.MeasurementMessage;
import de.suhail.device.boundary.dto.StatusMessage;
import de.suhail.device.control.DeviceRegistry;
import de.suhail.device.entity.CommandStatus;
import de.suhail.device.entity.Device;
import io.netty.handler.codec.mqtt.MqttQoS;
import io.quarkus.logging.Log;
import io.smallrye.reactive.messaging.mqtt.ReceivingMqttMessageMetadata;
import io.smallrye.reactive.messaging.mqtt.SendingMqttMessageMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;

@ApplicationScoped
public class MqttGateway {

    @Inject
    DeviceRegistry registry;

    @Inject
    ObjectMapper objectMapper;

    @Inject
    @Channel("commands")
    Emitter<byte[]> commands;

    public void sendCommand(String deviceId, CommandMessage command) {
        byte[] payload = objectMapper.writeValueAsBytes(command);
        String topic = "devices/" + deviceId + "/command";
        SendingMqttMessageMetadata metadata = new SendingMqttMessageMetadata(topic, MqttQoS.AT_LEAST_ONCE, false);
        commands.send(Message.of(payload).addMetadata(metadata));
    }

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
            boolean replayed = metadata.isRetain();
            Device updated = registry.statusReceived(deviceId, message.online(), message.intervalSeconds(), replayed);
            Log.infof("Updated: %s", updated);
        } catch (JacksonException e) {
            Log.warnf("Invalid status JSON from %s", deviceId);
        }
    }

    @Incoming("acks")
    public void onAck(byte[] payload, ReceivingMqttMessageMetadata metadata) {
        String deviceId = deviceIdFrom(metadata.getTopic());
        try {
            AckMessage message = objectMapper.readValue(payload, AckMessage.class);
            if (message.commandId() == null || message.status() == null) {
                Log.warnf("Ack from %s is missing commandId or status", deviceId);
                return;
            }
            CommandStatus result;
            if (message.status().equals("applied")) {
                result = CommandStatus.APPLIED;
            } else if (message.status().equals("rejected")) {
                result = CommandStatus.REJECTED;
            } else {
                Log.warnf("Ack from %s has unknown status '%s'", deviceId, message.status());
                return;
            }

            Device updated = registry.ackReceived(deviceId, message.commandId(), result);
            Log.infof("Updated: %s", updated);
        } catch (JacksonException e) {
            Log.warnf("Invalid ack JSON from %s", deviceId);
        }
    }

    private String deviceIdFrom(String topic) {
        return topic.split("/")[1];
    }
}