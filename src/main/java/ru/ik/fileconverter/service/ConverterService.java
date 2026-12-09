package ru.ik.fileconverter.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.ik.fileconverter.converter.FileType;
import ru.ik.fileconverter.converter.PdfConverter;
import ru.ik.fileconverter.dto.ConversionRequestEvent;
import ru.ik.fileconverter.exception.ErrorCode;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConverterService {

    private final FileStorage fileStorage;
    private final ConversionRecorder conversionRecorder;
    private final List<PdfConverter> converters;

    public void process(ConversionRequestEvent event) {
        if (!conversionRecorder.start(event)) {
            return;
        }
        try {
            byte[] source = fileStorage.download(event.sourcePath());
            FileType fileType = FileType.fromPath(event.sourcePath());
            PdfConverter converter = converters.stream()
                    .filter(c -> c.supports(fileType))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Нет конвертера для типа " + fileType));

            byte[] pdf = converter.convert(source);
            String resultPath = "output/" + event.eventId() + ".pdf";
            fileStorage.upload(resultPath, pdf);

            conversionRecorder.finish(event.eventId(), resultPath);
        } catch (Exception e) {
            log.error("Не удалось обработать событие {}", event.eventId(), e);
            conversionRecorder.fail(event.eventId(), ErrorCode.CONVERSION_FAILED);
        }
    }
}
