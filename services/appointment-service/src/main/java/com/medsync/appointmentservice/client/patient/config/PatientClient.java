package com.medsync.appointmentservice.client.patient.config;

import com.medsync.appointmentservice.client.patient.component.PatientClientFallbackFactory;
import com.medsync.appointmentservice.client.patient.dto.response.PatientResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "patient-service", fallbackFactory = PatientClientFallbackFactory.class)
public interface PatientClient {

    @GetMapping("/api/v1/patients/{id}")
    PatientResponse getPatientById(@PathVariable UUID id);

}
