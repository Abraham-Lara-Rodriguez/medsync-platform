package com.medsync.appointmentservice.client.doctor.config;

import com.medsync.appointmentservice.client.doctor.component.DoctorClientFallbackFactory;
import com.medsync.appointmentservice.client.doctor.dto.response.DoctorResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "doctor-service", fallbackFactory = DoctorClientFallbackFactory.class)
public interface DoctorClient {

    @GetMapping("/api/v1/doctors/{id}")
    DoctorResponse getDoctorById(@PathVariable UUID id);
}
