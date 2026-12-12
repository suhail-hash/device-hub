package de.suhail.device.boundary.dto;

public record AckMessage(String commandId, String status, Integer intervalSeconds) {}
