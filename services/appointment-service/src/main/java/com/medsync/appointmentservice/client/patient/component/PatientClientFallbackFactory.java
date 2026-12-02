package com.medsync.appointmentservice.client.patient.component;

import com.medsync.appointmentservice.client.component.DependencyFailureTranslator;
import com.medsync.appointmentservice.client.patient.config.PatientClient;
import com.medsync.appointmentservice.exception.custom.DependencyCallException.Dependency;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class PatientClientFallbackFactory implements FallbackFactory<PatientClient> {

    @Override
    public PatientClient create(Throwable cause) {
        return id -> {
            throw DependencyFailureTranslator.translate(Dependency.PATIENT, cause);
        };
    }
}
