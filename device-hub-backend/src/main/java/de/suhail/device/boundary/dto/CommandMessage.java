package de.suhail.device.boundary.dto;

public record CommandMessage(String commandId, String type, Integer intervalSeconds) {}
