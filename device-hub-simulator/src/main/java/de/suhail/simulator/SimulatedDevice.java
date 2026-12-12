package de.suhail.simulator;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import de.suhail.simulator.dto.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class SimulatedDevice implements MqttCallbackExtended {

    private final String deviceId;
    private final MqttClient client;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final Random random = new Random();
    private double currentValue = 20.0;
    private int intervalSeconds = 5;
    private ScheduledFuture<?> measurementTask;

    public SimulatedDevice(String deviceId, String brokerUrl) throws MqttException {
        this.deviceId = deviceId;
        this.client = new MqttClient(brokerUrl, deviceId, new MemoryPersistence());
    }

    public void start() throws MqttException {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setKeepAliveInterval(10);
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        options.setWill(topic("status"), json(new StatusMessage(false, intervalSeconds)), 1, true);

        client.setCallback(this);
        client.connect(options);
        startReporting();
    }

    public void stop() {
        timer.shutdown();
        try {
            publish("status", new StatusMessage(false, intervalSeconds), 1, true);
            client.disconnect();
            System.out.println(deviceId + " disconnected cleanly");
        } catch (MqttException e) {
            System.err.println(deviceId + " could not disconnect cleanly: " + e.getMessage());
        }
    }

    private void publishMeasurement() {
        currentValue += random.nextDouble() - 0.5;
        double rounded = Math.round(currentValue * 10) / 10.0;
        try {
            publish("measurement", new MeasurementMessage(rounded), 0, false);
            System.out.println(deviceId + " sent " + rounded);
        } catch (MqttException e) {
            System.err.println(deviceId + " could not send measurement: " + e.getMessage());
        }
    }

    private void publish(String type, Object message, int qos, boolean retained) throws MqttException {
        client.publish(topic(type), json(message), qos, retained);
    }

    private String topic(String type) {
        return "devices/" + deviceId + "/" + type;
    }

    private byte[] json(Object message) {
        return mapper.writeValueAsBytes(message);
    }

    private void startReporting() {
        if (measurementTask != null) {
            measurementTask.cancel(false);
        }
        measurementTask = timer.scheduleAtFixedRate(this::publishMeasurement, 0, intervalSeconds, TimeUnit.SECONDS);
    }

    public static void main(String[] args) throws MqttException {
        String deviceId = System.getenv("DEVICE_ID");
        if (deviceId == null || deviceId.isBlank()) {
            System.err.println("""
                    DEVICE_ID is not set. Start the simulator like this:

                      PowerShell:  $env:DEVICE_ID="sensor-1"; ./mvnw compile exec:java
                      Bash:        DEVICE_ID=sensor-1 ./mvnw compile exec:java
                      cmd:         set DEVICE_ID=sensor-1 && mvnw compile exec:java
                    """);
            System.exit(1);
        }
        String host = System.getenv().getOrDefault("MQTT_HOST", "localhost");

        SimulatedDevice device = new SimulatedDevice(deviceId, "tcp://" + host + ":1883");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> device.stop()));
        device.start();
        System.out.println(deviceId + " started");
    }

    @Override
    public void connectComplete(boolean reconnect, String serverURI) {
        System.out.println(deviceId + (reconnect ? " reconnected" : " connected"));
        timer.execute(this::announceAndSubscribe);
    }

    @Override
    public void connectionLost(Throwable cause) {
        System.err.println(deviceId + " lost connection: " + cause.getMessage());
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        String json = new String(message.getPayload(), StandardCharsets.UTF_8);
        timer.execute(() -> handleCommand(json));
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
        // no-op
    }

    private void announceAndSubscribe() {
        try {
            client.subscribe(topic("command"), 1);
            publish("status", new StatusMessage(true, intervalSeconds), 1, true);
        } catch (MqttException e) {
            System.err.println(deviceId + " could not subscribe or announce: " + e.getMessage());
        }
    }

    private void handleCommand(String json) {
        CommandMessage command;
        try {
            command = mapper.readValue(json, CommandMessage.class);
        } catch (JacksonException e) {
            System.err.println(deviceId + " ignored invalid command: " + json);
            return;
        }

        boolean valid = "setInterval".equals(command.type())
                && command.intervalSeconds() != null
                && command.intervalSeconds() >= 1
                && command.intervalSeconds() <= 3600;

        String status;
        if (valid) {
            intervalSeconds = command.intervalSeconds();
            startReporting();
            status = "applied";
        } else {
            status = "rejected";
        }
        System.out.println(deviceId + " " + status + " command " + command.commandId()
                + ", interval is now " + intervalSeconds + " s");

        try {
            publish("ack", new AckMessage(command.commandId(), status, intervalSeconds), 1, false);
            publish("status", new StatusMessage(true, intervalSeconds), 1, true);
        } catch (MqttException e) {
            System.err.println(deviceId + " could not send ack: " + e.getMessage());
        }
    }
}