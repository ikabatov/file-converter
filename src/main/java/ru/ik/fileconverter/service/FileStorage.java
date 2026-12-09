package ru.ik.fileconverter.service;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class FileStorage {

    private final MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucket;

    public byte[] download(String path) {
        try (InputStream in = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucket)
                        .object(path)
                        .build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось скачать файл " + path, e);
        }
    }

    public void upload(String path, byte[] content) {
        try (InputStream in = new ByteArrayInputStream(content)) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .object(path)
                            .stream(in, content.length, -1)
                            .contentType("application/pdf")
                            .build());
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось загрузить файл " + path, e);
        }
    }
}
