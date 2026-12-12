package de.suhail.device.boundary;

import io.smallrye.mutiny.Multi;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.eclipse.microprofile.reactive.messaging.Channel;
import org.jboss.resteasy.reactive.RestStreamElementType;

import de.suhail.device.boundary.dto.CommandAcceptedDto;
import de.suhail.device.boundary.dto.CommandMessage;
import de.suhail.device.boundary.dto.DeviceDto;
import de.suhail.device.boundary.dto.IntervalRequest;
import de.suhail.device.control.DeviceRegistry;
import de.suhail.device.entity.Device;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Path("/devices")
public class DeviceResource {
    @Inject
    @Channel("device-updates")
    Multi<Device> updates;

    @Inject
    DeviceRegistry registry;

    @Inject
    MqttGateway gateway;

    @GET
    public List<DeviceDto> all() {
        List<DeviceDto> result = new ArrayList<>();
        for (Device device : registry.all()) {
            result.add(DeviceDto.from(device));
        }
        return result;
    }

    @GET
    @Path("/stream")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    public Multi<DeviceDto> stream() {
        return updates.map(DeviceDto::from);
    }

    @POST
    @Path("/{id}/interval")
    public Response changeInterval(@PathParam("id") String deviceId, IntervalRequest request) {
        if (request == null || request.intervalSeconds() == null
                || request.intervalSeconds() < 1 || request.intervalSeconds() > 3600) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("intervalSeconds must be between 1 and 3600").build();
        }

        Optional<Device> device = registry.find(deviceId);
        if (device.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity("Unknown device: " + deviceId).build();
        }
        if (!device.get().online()) {
            return Response.status(Response.Status.CONFLICT)
                    .entity("Device " + deviceId + " is offline").build();
        }

        String commandId = UUID.randomUUID().toString();
        registry.commandSent(deviceId, commandId, request.intervalSeconds()); // Mark command as sent [Order Matters]
        gateway.sendCommand(deviceId, new CommandMessage(commandId, "setInterval", request.intervalSeconds())); // Send command to device
        return Response.accepted(new CommandAcceptedDto(commandId)).build();
    }
}