package com.medsync.appointmentservice.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Getter
@Entity
@Table(name = "appointment_outbox")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppointmentOutboxEvent {

    @Id
    @Column(name = "event_id", updatable = false)
    private UUID eventId;

    @Column(name = "appointment_id", nullable = false, updatable = false)
    private UUID appointmentId;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "published_at")
    private Instant publishedAt;

    public static AppointmentOutboxEvent create(UUID eventId, UUID appointmentId, String payload, Instant createdAt) {
        AppointmentOutboxEvent event = new AppointmentOutboxEvent();
        event.eventId = Objects.requireNonNull(eventId, "eventId");
        event.appointmentId = Objects.requireNonNull(appointmentId, "appointmentId");
        event.payload = Objects.requireNonNull(payload, "payload");
        event.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        event.nextAttemptAt = createdAt;
        return event;
    }

    public void markPublished(Instant publishedAt) {
        this.publishedAt = publishedAt;
    }

    public void scheduleRetry(Instant nextAttemptAt) {
        this.attempts++;
        this.nextAttemptAt = nextAttemptAt;
    }
}
