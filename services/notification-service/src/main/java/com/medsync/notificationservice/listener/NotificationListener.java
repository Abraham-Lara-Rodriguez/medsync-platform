package com.medsync.notificationservice.listener;

import com.medsync.notificationservice.event.AppointmentEvent;
import com.medsync.notificationservice.send.NotificationSend;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final JsonMapper jsonMapper;
    private final NotificationSend notificationSend;

    @KafkaListener(topics = "notification-service-group")
    public void listen(String message) {
        AppointmentEvent event = jsonMapper.readValue(message, AppointmentEvent.class);
        if (event == null
                || isBlank(event.eventId())
                || isBlank(event.appointmentId())
                || !"AppointmentScheduled".equals(event.eventType())) {
            throw new IllegalArgumentException("Invalid appointment event");
        }

        notificationSend.sendAppointmentScheduled(event);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
