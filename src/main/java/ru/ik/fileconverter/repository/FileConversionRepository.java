package ru.ik.fileconverter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.ik.fileconverter.entity.FileConversion;

import java.util.Optional;
import java.util.UUID;

public interface FileConversionRepository extends JpaRepository<FileConversion, Long> {

    Optional<FileConversion> findByEventId(UUID eventId);
}
