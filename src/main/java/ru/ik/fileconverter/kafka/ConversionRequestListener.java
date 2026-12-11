package ru.ik.fileconverter.kafka;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.ik.fileconverter.dto.ConversionRequestEvent;
import ru.ik.fileconverter.service.ConverterService;

@Component
@RequiredArgsConstructor
public class ConversionRequestListener {

    private final ConverterService converterService;

    @KafkaListener(topics = "file-conversion-requests")
    public void onMessage(ConversionRequestEvent event) {
        converterService.process(event);
    }
}
