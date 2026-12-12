package de.suhail.simulator.dto;

public record CommandMessage(String commandId, String type, Integer intervalSeconds) {}
