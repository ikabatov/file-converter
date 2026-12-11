package ru.ik.fileconverter.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "file_conversion")
@NoArgsConstructor
@Getter
@Setter
public class FileConversion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "source_path", nullable = false)
    private String sourcePath;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ConversionStatus status;

    @Column(name = "result_path")
    private String resultPath;

    @Column(name = "error_code")
    private String errorCode;
}
