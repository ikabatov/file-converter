package ru.ik.fileconverter.dto;

import java.util.UUID;

public record ConversionRequestEvent(UUID eventId, String sourcePath) {
}