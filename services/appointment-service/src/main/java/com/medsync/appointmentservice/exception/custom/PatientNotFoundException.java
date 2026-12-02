package com.medsync.appointmentservice.exception.custom;

public class PatientNotFoundException extends RuntimeException {
    public PatientNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }


    public PatientNotFoundException(String message) {
        super(message);
    }
}
