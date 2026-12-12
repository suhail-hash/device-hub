package de.suhail.simulator;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import tools.jackson.databind.ObjectMapper;

import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SimulatedDevice {

    private final String deviceId;
    private final MqttClient client;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final Random random = new Random();
    private double currentValue = 20.0;

    public SimulatedDevice(String deviceId, String brokerUrl) throws MqttException {
        this.deviceId = deviceId;
        this.client = new MqttClient(brokerUrl, deviceId, new MemoryPersistence());
    }

    public void start() throws MqttException {
        MqttConnectOptions options = new MqttConnectOptions();
        options.setKeepAliveInterval(10);
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        options.setWill(topic("status"), json(new StatusMessage(false)), 1, true);

        client.connect(options);
        publish("status", new StatusMessage(true), 1, true);

        timer.scheduleAtFixedRate(() -> publishMeasurement(), 0, 5, TimeUnit.SECONDS);
    }

    public void stop() {
        timer.shutdown();
        try {
            publish("status", new StatusMessage(false), 1, true);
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
}