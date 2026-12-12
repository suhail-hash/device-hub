package de.suhail.device.boundary;

import io.smallrye.mutiny.Multi;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.jboss.resteasy.reactive.RestStreamElementType;

import de.suhail.device.boundary.dto.DeviceDto;
import de.suhail.device.control.DeviceRegistry;
import de.suhail.device.entity.Device;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

import java.util.ArrayList;
import java.util.List;

@Path("/devices")
public class DeviceResource {
    @Inject
    @Channel("device-updates")
    Multi<Device> updates;

    @Inject
    DeviceRegistry registry;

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
}