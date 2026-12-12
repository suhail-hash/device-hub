package de.suhail.simulator.dto;

public record AckMessage(String commandId, String status, int intervalSeconds) {}
