package com.medsync.appointmentservice.client.component;

import com.medsync.appointmentservice.exception.custom.DependencyCallException;
import com.medsync.appointmentservice.exception.custom.DependencyCallException.Dependency;
import com.medsync.appointmentservice.exception.custom.DependencyCallException.Reason;
import com.medsync.appointmentservice.exception.custom.DoctorNotFoundException;
import com.medsync.appointmentservice.exception.custom.PatientNotFoundException;
import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeoutException;

public final class DependencyFailureTranslator {

    private DependencyFailureTranslator() {
    }

    public static RuntimeException translate(Dependency dependency, Throwable cause) {
        FeignException response = findCause(cause, FeignException.class);
        int status = response == null ? -1 : response.status();
        if (status == 404) {
            return switch (dependency) {
                case PATIENT -> new PatientNotFoundException("The selected patient was not found.", cause);
                case DOCTOR -> new DoctorNotFoundException("The selected doctor was not found.", cause);
            };
        }

        Reason reason;
        if (status == 504 || findCause(cause, TimeoutException.class) != null
                || findCause(cause, SocketTimeoutException.class) != null
                || findCause(cause, HttpTimeoutException.class) != null) {
            reason = Reason.TIMEOUT;
        } else if (status == 401 || status == 403) {
            reason = Reason.ACCESS_DENIED;
        } else if (status == 429 || status == 503 || findCause(cause, CallNotPermittedException.class) != null
                || (status < 0 && (response instanceof RetryableException || findCause(cause, IOException.class) != null))) {
            reason = Reason.UNAVAILABLE;
        } else if (response != null) {
            reason = Reason.UNEXPECTED_RESPONSE;
        } else if (cause instanceof RuntimeException unexpected) {
            return unexpected;
        } else {
            return new IllegalStateException("Unexpected dependency failure", cause);
        }
        return new DependencyCallException(dependency, reason, cause);
    }

    private static <T extends Throwable> T findCause(Throwable cause, Class<T> type) {
        for (Throwable current = cause; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
        }
        return null;
    }
}
