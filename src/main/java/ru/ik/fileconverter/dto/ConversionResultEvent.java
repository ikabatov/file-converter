package ru.ik.fileconverter.dto;

import ru.ik.fileconverter.entity.ConversionStatus;

import java.util.UUID;

public record ConversionResultEvent(
        UUID eventId,
        UUID requestEventId,
        ConversionStatus status,
        String resultPath,
        String errorCode) {
}
