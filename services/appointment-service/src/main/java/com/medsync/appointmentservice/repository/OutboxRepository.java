package com.medsync.appointmentservice.repository;

import com.medsync.appointmentservice.domain.entity.AppointmentOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OutboxRepository extends JpaRepository<AppointmentOutboxEvent, UUID> {
    @Query(value = """
        SELECT *
        FROM appointment_outbox
        WHERE published_at IS NULL
          AND next_attempt_at <= now()
        ORDER BY next_attempt_at, created_at, event_id
        LIMIT 1
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    Optional<AppointmentOutboxEvent> lockNextPending();
}
