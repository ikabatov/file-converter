package ru.ik.fileconverter.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.ik.fileconverter.entity.Outbox;
import ru.ik.fileconverter.repository.OutboxRepository;

import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPoller {

    private static final String TOPIC = "file-conversion-results";
    private final OutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelay = 5000)
    public void publish() {
        List<Outbox> events = outboxRepository.findByPublishedAtIsNull();
        for (Outbox event : events) {
            try {
                kafkaTemplate.send(TOPIC, event.getId().toString(), event.getPayload()).get();
                event.setPublishedAt(OffsetDateTime.now());
                outboxRepository.save(event);
            } catch (Exception e) {
                log.error("Не удалось отправить событие {}", event.getId(), e);
                break;
            }
        }
    }
}