package ru.ik.fileconverter;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import ru.ik.fileconverter.dto.ConversionRequestEvent;
import ru.ik.fileconverter.dto.ConversionResultEvent;
import ru.ik.fileconverter.entity.ConversionStatus;
import ru.ik.fileconverter.entity.FileConversion;
import ru.ik.fileconverter.entity.Outbox;
import ru.ik.fileconverter.exception.ErrorCode;
import ru.ik.fileconverter.repository.FileConversionRepository;
import ru.ik.fileconverter.repository.InboxRepository;
import ru.ik.fileconverter.repository.OutboxRepository;
import ru.ik.fileconverter.service.FileStorage;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class FileConversionIntegrationTest {

    private static final String REQUEST_TOPIC = "file-conversion-requests";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private FileStorage fileStorage;

    @Autowired
    private FileConversionRepository fileConversionRepository;

    @Autowired
    private InboxRepository inboxRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private JsonMapper jsonMapper;

    @Value("${minio.bucket}")
    private String bucket;

    @BeforeEach
    void setUp() throws Exception {
        outboxRepository.deleteAll();
        fileConversionRepository.deleteAll();
        inboxRepository.deleteAll();

        BucketExistsArgs checkArgs = BucketExistsArgs.builder()
                .bucket(bucket)
                .build();
        boolean bucketExists = minioClient.bucketExists(checkArgs);

        if (!bucketExists) {
            MakeBucketArgs createArgs = MakeBucketArgs.builder()
                    .bucket(bucket)
                    .build();
            minioClient.makeBucket(createArgs);
        }
    }

    @Test
    void shouldConvertTxtToPdfAndPublishResult() throws Exception {
        UUID eventId = UUID.randomUUID();
        String sourcePath = "input/" + eventId + ".txt";
        String expectedResultPath = "output/" + eventId + ".pdf";
        byte[] txtBytes = "Hello from Moscow!".getBytes(StandardCharsets.UTF_8);

        uploadSourceFile(sourcePath, txtBytes);

        ConversionRequestEvent request = new ConversionRequestEvent(eventId, sourcePath);
        sendRequestEvent(request);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            Optional<FileConversion> optionalConversion = fileConversionRepository.findByEventId(eventId);
            assertThat(optionalConversion).isPresent();

            FileConversion conversion = optionalConversion.get();
            assertThat(conversion.getStatus()).isEqualTo(ConversionStatus.DONE);
            assertThat(conversion.getResultPath()).isEqualTo(expectedResultPath);
            assertThat(conversion.getErrorCode()).isNull();

            boolean savedInInbox = inboxRepository.existsById(eventId);
            assertThat(savedInInbox).isTrue();

            List<Outbox> outboxList = outboxRepository.findAll();
            assertThat(outboxList).hasSize(1);
            assertThat(outboxList.getFirst().getPublishedAt()).isNotNull();
        });

        byte[] pdfBytes = fileStorage.download(expectedResultPath);
        int pageCount = countPdfPages(pdfBytes);
        assertThat(pageCount).isEqualTo(1);

        Outbox outbox = outboxRepository.findAll().getFirst();
        ConversionResultEvent resultEvent = jsonMapper.readValue(outbox.getPayload(), ConversionResultEvent.class);
        assertThat(resultEvent.requestEventId()).isEqualTo(eventId);
        assertThat(resultEvent.status()).isEqualTo(ConversionStatus.DONE);
        assertThat(resultEvent.resultPath()).isEqualTo(expectedResultPath);
        assertThat(resultEvent.errorCode()).isNull();
    }

    @Test
    void shouldConvertZipToSingleMergedPdf() throws Exception {
        UUID eventId = UUID.randomUUID();
        String sourcePath = "input/" + eventId + ".zip";
        String expectedResultPath = "output/" + eventId + ".pdf";
        byte[] zipBytes = readTestResource("/files/sample.zip");

        uploadSourceFile(sourcePath, zipBytes);

        ConversionRequestEvent request = new ConversionRequestEvent(eventId, sourcePath);
        sendRequestEvent(request);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            Optional<FileConversion> optionalConversion = fileConversionRepository.findByEventId(eventId);
            assertThat(optionalConversion).isPresent();

            FileConversion conversion = optionalConversion.get();
            assertThat(conversion.getStatus()).isEqualTo(ConversionStatus.DONE);

            List<Outbox> unpublished = outboxRepository.findByPublishedAtIsNull();
            assertThat(unpublished).isEmpty();
        });

        byte[] pdfBytes = fileStorage.download(expectedResultPath);
        int pageCount = countPdfPages(pdfBytes);
        assertThat(pageCount).isEqualTo(2);
    }

    @Test
    void shouldIgnoreDuplicateEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        String sourcePath = "input/" + eventId + ".txt";
        byte[] txtBytes = "Original content".getBytes(StandardCharsets.UTF_8);

        uploadSourceFile(sourcePath, txtBytes);

        ConversionRequestEvent firstRequest = new ConversionRequestEvent(eventId, sourcePath);
        sendRequestEvent(firstRequest);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            Optional<FileConversion> optionalConversion = fileConversionRepository.findByEventId(eventId);
            assertThat(optionalConversion).isPresent();
            assertThat(optionalConversion.get().getStatus()).isEqualTo(ConversionStatus.DONE);
            assertThat(outboxRepository.findByPublishedAtIsNull()).isEmpty();
        });

        // Повторно отправляем тот же eventId с несуществующим файлом
        // если дубликат не пропустится то статус сломается на failed
        ConversionRequestEvent duplicateRequest = new ConversionRequestEvent(eventId, "input/does-not-exist.txt");
        sendRequestEvent(duplicateRequest);

        // Отправляем второе событие
        UUID nextEventId = UUID.randomUUID();
        String nextPath = "input/" + nextEventId + ".txt";
        uploadSourceFile(nextPath, "Next file".getBytes(StandardCharsets.UTF_8));
        sendRequestEvent(new ConversionRequestEvent(nextEventId, nextPath));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            Optional<FileConversion> optionalNext = fileConversionRepository.findByEventId(nextEventId);
            assertThat(optionalNext).isPresent();
            assertThat(optionalNext.get().getStatus()).isEqualTo(ConversionStatus.DONE);
            assertThat(outboxRepository.findByPublishedAtIsNull()).isEmpty();
        });

        FileConversion original = fileConversionRepository.findByEventId(eventId).orElseThrow();
        assertThat(original.getStatus()).isEqualTo(ConversionStatus.DONE);
        assertThat(original.getErrorCode()).isNull();
        assertThat(outboxRepository.count()).isEqualTo(2);
    }

    @Test
    void shouldMarkFailedAndPublishErrorWhenFileNotFound() throws Exception {
        UUID eventId = UUID.randomUUID();
        String missingPath = "input/missing-" + eventId + ".txt";

        ConversionRequestEvent request = new ConversionRequestEvent(eventId, missingPath);
        sendRequestEvent(request);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            Optional<FileConversion> optionalConversion = fileConversionRepository.findByEventId(eventId);
            assertThat(optionalConversion).isPresent();

            FileConversion conversion = optionalConversion.get();
            assertThat(conversion.getStatus()).isEqualTo(ConversionStatus.FAILED);
            assertThat(conversion.getErrorCode()).isEqualTo(ErrorCode.CONVERSION_FAILED.name());
            assertThat(conversion.getResultPath()).isNull();

            List<Outbox> outboxList = outboxRepository.findAll();
            assertThat(outboxList).hasSize(1);
            assertThat(outboxList.getFirst().getPublishedAt()).isNotNull();
        });

        Outbox outbox = outboxRepository.findAll().getFirst();
        ConversionResultEvent resultEvent = jsonMapper.readValue(outbox.getPayload(), ConversionResultEvent.class);
        assertThat(resultEvent.requestEventId()).isEqualTo(eventId);
        assertThat(resultEvent.status()).isEqualTo(ConversionStatus.FAILED);
        assertThat(resultEvent.resultPath()).isNull();
        assertThat(resultEvent.errorCode()).isEqualTo(ErrorCode.CONVERSION_FAILED.name());
    }

    private void uploadSourceFile(String path, byte[] content) throws Exception {
        try (ByteArrayInputStream in = new ByteArrayInputStream(content)) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(path)
                    .stream(in, content.length, -1)
                    .build());
        }
    }

    private void sendRequestEvent(ConversionRequestEvent event) throws Exception {
        String key = event.eventId().toString();
        String json = jsonMapper.writeValueAsString(event);
        kafkaTemplate.send(REQUEST_TOPIC, key, json).get();
    }

    private byte[] readTestResource(String resourcePath) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(resourcePath)) {
            return in.readAllBytes();
        }
    }

    private int countPdfPages(byte[] pdfBytes) throws Exception {
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            return reader.getNumberOfPages();
        } finally {
            reader.close();
        }
    }
}
