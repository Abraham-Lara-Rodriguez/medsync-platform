package com.medsync.appointmentservice.outbox;

import com.medsync.appointmentservice.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
public class AppointmentOutboxPublisher {
    private final OutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    private static final Logger log = LoggerFactory.getLogger(AppointmentOutboxPublisher.class);

    @Scheduled(fixedDelay = 5_000)
    @Transactional
    public void publishNext() {
        var pending = outboxRepository.lockNextPending();
        if (pending.isEmpty()) {
            return;
        }

        var event = pending.get();

        try {
            kafkaTemplate.send(
                    "notification-service-group",
                    event.getAppointmentId().toString(),
                    event.getPayload()
            ).get(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing appointment outbox event", e);
        } catch (ExecutionException | TimeoutException | KafkaException e) {
            event.scheduleRetry(Instant.now().plusSeconds(30));
            log.warn("Failed to publish appointment event {}. Will retry.", event.getEventId(), e);
            return;
        }
        event.markPublished(Instant.now());
        log.info("Kafka acknowledged appointment event {}", event.getEventId());
    }
}
