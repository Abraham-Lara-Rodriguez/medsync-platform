package com.medsync.appointmentservice.service;

import com.medsync.appointmentservice.client.doctor.config.DoctorClient;
import com.medsync.appointmentservice.client.doctor.dto.response.DoctorResponse;
import com.medsync.appointmentservice.client.doctor.enums.DoctorStatus;
import com.medsync.appointmentservice.client.patient.config.PatientClient;
import com.medsync.appointmentservice.client.patient.dto.response.PatientResponse;
import com.medsync.appointmentservice.client.patient.enums.PatientStatus;
import com.medsync.appointmentservice.domain.entity.Appointment;
import com.medsync.appointmentservice.domain.entity.AppointmentOutboxEvent;
import com.medsync.appointmentservice.domain.enums.AppointmentStatus;
import com.medsync.appointmentservice.domain.validator.AppointmentScheduleValidator;
import com.medsync.appointmentservice.dto.request.CreateAppointmentRequest;
import com.medsync.appointmentservice.dto.request.UpdateAppointmentRequest;
import com.medsync.appointmentservice.dto.request.UpdateAppointmentStatusRequest;
import com.medsync.appointmentservice.dto.response.AppointmentResponse;
import com.medsync.appointmentservice.exception.custom.*;
import com.medsync.appointmentservice.mapper.AppointmentMapper;
import com.medsync.appointmentservice.repository.AppointmentRepository;
import com.medsync.appointmentservice.repository.OutboxRepository;
import com.medsync.commoncore.error.custom.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AppointmentServiceImpl implements AppointmentService {

    private final JsonMapper jsonMapper;
    private final DoctorClient doctorClient;
    private final PatientClient patientClient;
    private final OutboxRepository outboxRepository;
    private final AppointmentMapper appointmentMapper;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentScheduleValidator appointmentScheduleValidator;


    @Override
    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getAllAppointments(Pageable pageable) {
        return appointmentRepository.findAll(pageable).map(appointmentMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public AppointmentResponse getAppointmentById(UUID id) {
        Appointment appointment = findAppointmentOrThrow(id);
        return appointmentMapper.toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse createAppointment(CreateAppointmentRequest request) {

        // 1. Patient must exist and be active
        PatientResponse patient = checkPatient(request.patientId());

        // 2. Doctor must exist and be active
        DoctorResponse doctor = checkDoctor(request.doctorId());

        // 3. Validate date/time
        validateSchedule(
                request.doctorId(),
                request.appointmentDate(),
                request.startTime(),
                request.endTime(),
                null
        );

        // 4. Create appointment
        Appointment appointment = Appointment.create(
                request.patientId(),
                request.doctorId(),
                request.type(),
                request.reason(),
                request.notes()
        );

        appointment.updateSchedule(
                request.appointmentDate(),
                request.startTime(),
                request.endTime()
        );

        Appointment savedAppointment = appointmentRepository.save(appointment);
        UUID eventId = UUID.randomUUID();
        String payload = buildAppointmentScheduledPayload(savedAppointment, eventId, patient, doctor);
        outboxRepository.save(AppointmentOutboxEvent.create(
                eventId,
                savedAppointment.getId(),
                payload,
                Instant.now()
        ));
        return appointmentMapper.toResponse(savedAppointment);
    }

    @Override
    @Transactional
    public AppointmentResponse updateAppointment(UpdateAppointmentRequest request, UUID id) {
        Appointment appointment = findAppointmentOrThrow(id);

        // 1. Validate whether appointment can be modified
        validateAppointmentCanBeModified(appointment);

        // 2. Validate date/time and doctor availability
        validateSchedule(
                appointment.getDoctorId(),
                request.appointmentDate(),
                request.startTime(),
                request.endTime(),
                id
        );

        // 3. Update schedule
        appointment.updateSchedule(
                request.appointmentDate(),
                request.startTime(),
                request.endTime()
        );

        appointment.setType(request.type());
        appointment.setReason(request.reason());
        appointment.setNotes(request.notes());
        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    @Override
    @Transactional
    public AppointmentResponse updateAppointmentStatus(UpdateAppointmentStatusRequest request, UUID id) {
        Appointment appointment = findAppointmentOrThrow(id);

        switch (request.status()) {
            case CONFIRMED -> appointment.confirm();
            case COMPLETED -> appointment.complete();
            case CANCELLED -> appointment.cancel();
            case NO_SHOW -> appointment.markNoShow();
            case SCHEDULED -> throw new InvalidAppointmentStatusTransitionException(
                    "Appointment cannot be manually returned to SCHEDULED"
            );
        }

        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    /* ================= HELPERS ================= */
    private String buildAppointmentScheduledPayload(Appointment appointment, UUID eventId, PatientResponse patient, DoctorResponse doctor) {
        String doctorName = (Objects.toString(doctor.firstName(), "").strip() + " "
                + Objects.toString(doctor.lastName(), "").strip()).strip();

        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("eventType", "AppointmentScheduled");
        payload.put("eventId", eventId.toString());
        payload.put("appointmentId", appointment.getId().toString());
        payload.put("patientId", appointment.getPatientId().toString());
        payload.put("appointmentDate", appointment.getAppointmentDate().toString());
        payload.put("startTime", appointment.getStartTime().toString());
        payload.put("endTime", appointment.getEndTime().toString());
        payload.put("doctorId", appointment.getDoctorId().toString());
        payload.put("type", appointment.getType().name());
        payload.put("recipientEmail", patient.email());
        payload.put("patientFirstName", patient.firstName());
        payload.put("doctorName", doctorName.isEmpty() ? null : doctorName);
        payload.put("doctorSpecialty", doctor.specialty() == null ? null : doctor.specialty().name());
        return jsonMapper.writeValueAsString(payload);
    }

    private Appointment findAppointmentOrThrow(UUID id) {
        return appointmentRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(
                        "Appointment not found with id: " + id
                )
        );
    }

    private void validateAppointmentCanBeModified(Appointment appointment) {
        if (appointment.getStatus() == AppointmentStatus.COMPLETED
                || appointment.getStatus() == AppointmentStatus.CANCELLED
                || appointment.getStatus() == AppointmentStatus.NO_SHOW) {

            throw new AppointmentModificationNotAllowedException(
                    "Appointment cannot be modified in status "
                            + appointment.getStatus()
            );
        }
    }

    private PatientResponse checkPatient(UUID id) {
        PatientResponse patient = patientClient.getPatientById(id);

        if (patient == null) {
            throw new PatientNotFoundException(
                    "Patient not found with id: " + id
            );
        }

        if (patient.status() != PatientStatus.ACTIVE) {
            throw new PatientInactiveException(
                    "Patient is not active"
            );
        }

        return patient;
    }

    private DoctorResponse checkDoctor(UUID id) {
        DoctorResponse doctor = doctorClient.getDoctorById(id);

        if (doctor == null) {
            throw new DoctorNotFoundException(
                    "Doctor not found with id: " + id
            );
        }

        if (doctor.status() != DoctorStatus.ACTIVE) {
            throw new DoctorInactiveException("Doctor is not active");
        }
        return doctor;
    }

    private void validateSchedule(UUID doctorId, LocalDate appointmentDate, LocalTime startTime, LocalTime endTime, UUID appointmentId) {
        appointmentScheduleValidator.validate(
                appointmentDate,
                startTime,
                endTime
        );

        boolean overlapping = appointmentRepository.existsOverlappingAppointment(
                doctorId,
                appointmentDate,
                startTime,
                endTime,
                appointmentId
        );

        if (overlapping) {
            throw new AppointmentConflictException(
                    "Doctor already has an appointment during the requested time"
            );
        }
    }
}
