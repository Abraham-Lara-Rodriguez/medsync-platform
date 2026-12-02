package com.medsync.appointmentservice.exception.custom;

public class DoctorNotFoundException extends RuntimeException {
    public DoctorNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }

    public DoctorNotFoundException(String message) {
        super(message);
    }
}
