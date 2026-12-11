package ru.ik.fileconverter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.ik.fileconverter.entity.Outbox;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<Outbox, UUID> {

    List<Outbox> findByPublishedAtIsNull();
}
