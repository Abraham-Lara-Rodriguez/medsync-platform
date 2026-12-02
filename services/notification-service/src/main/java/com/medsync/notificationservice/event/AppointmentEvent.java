package com.medsync.notificationservice.event;

public record AppointmentEvent(
        String eventType,
        String eventId,
        String appointmentId,
        String patientId,
        String appointmentDate,
        String startTime,
        String endTime,
        String doctorId,
        String type,
        String recipientEmail,
        String patientFirstName,
        String doctorName,
        String doctorSpecialty
) {}
