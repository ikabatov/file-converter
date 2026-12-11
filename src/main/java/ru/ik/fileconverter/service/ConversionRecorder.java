package ru.ik.fileconverter.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.ik.fileconverter.dto.ConversionRequestEvent;
import ru.ik.fileconverter.dto.ConversionResultEvent;
import ru.ik.fileconverter.entity.ConversionStatus;
import ru.ik.fileconverter.entity.FileConversion;
import ru.ik.fileconverter.entity.Inbox;
import ru.ik.fileconverter.entity.Outbox;
import ru.ik.fileconverter.exception.ErrorCode;
import ru.ik.fileconverter.repository.FileConversionRepository;
import ru.ik.fileconverter.repository.InboxRepository;
import ru.ik.fileconverter.repository.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversionRecorder {

    private final InboxRepository inboxRepository;
    private final FileConversionRepository conversionRepository;
    private final OutboxRepository outboxRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public boolean start(ConversionRequestEvent event) {
        Optional<FileConversion> existing = conversionRepository.findByEventId(event.eventId());
        if (existing.isPresent()) {
            boolean inProgress = existing.get().getStatus() == ConversionStatus.PROCESSING;
            log.info("Событие {} уже есть, статус {}, обрабатываем заново: {}",
                    event.eventId(), existing.get().getStatus(), inProgress);
            return inProgress;
        }
        Inbox inbox = new Inbox();
        inbox.setEventId(event.eventId());
        inboxRepository.save(inbox);

        FileConversion conversion = new FileConversion();
        conversion.setEventId(event.eventId());
        conversion.setSourcePath(event.sourcePath());
        conversion.setStatus(ConversionStatus.PROCESSING);
        conversionRepository.save(conversion);
        return true;
    }

    @Transactional
    public void finish(UUID eventId, String resultPath) {
        FileConversion fileConversion = conversionRepository.findByEventId(eventId).orElseThrow(
                () -> new IllegalArgumentException("Объект не найден с таким eventId " + eventId));
        fileConversion.setStatus(ConversionStatus.DONE);
        fileConversion.setResultPath(resultPath);
        saveResultEvent(fileConversion);
    }

    @Transactional
    public void fail(UUID eventId, ErrorCode errorCode) {
        FileConversion fileConversion = conversionRepository.findByEventId(eventId).orElseThrow(
                () -> new IllegalArgumentException("Объект не найден с таким eventId " + eventId));
        fileConversion.setStatus(ConversionStatus.FAILED);
        fileConversion.setErrorCode(errorCode.name());
        saveResultEvent(fileConversion);
    }

    private void saveResultEvent(FileConversion fileConversion) {
        UUID resultEventId = UUID.randomUUID();

        ConversionResultEvent result = new ConversionResultEvent(
                resultEventId,
                fileConversion.getEventId(),
                fileConversion.getStatus(),
                fileConversion.getResultPath(),
                fileConversion.getErrorCode());

        Outbox outbox = new Outbox();
        outbox.setId(resultEventId);
        outbox.setAggregate("file-conversion");
        outbox.setPayload(jsonMapper.writeValueAsString(result));
        outboxRepository.save(outbox);
    }
}
