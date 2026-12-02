package com.medsync.appointmentservice.client.doctor.component;

import com.medsync.appointmentservice.client.component.DependencyFailureTranslator;
import com.medsync.appointmentservice.client.doctor.config.DoctorClient;
import com.medsync.appointmentservice.exception.custom.DependencyCallException.Dependency;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class DoctorClientFallbackFactory implements FallbackFactory<DoctorClient> {

    @Override
    public DoctorClient create(Throwable cause) {
        return id -> {
            throw DependencyFailureTranslator.translate(Dependency.DOCTOR, cause);
        };
    }
}
