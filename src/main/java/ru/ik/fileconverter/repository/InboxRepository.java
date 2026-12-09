package ru.ik.fileconverter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.ik.fileconverter.entity.Inbox;

import java.util.UUID;

public interface InboxRepository extends JpaRepository<Inbox, UUID> {
}
