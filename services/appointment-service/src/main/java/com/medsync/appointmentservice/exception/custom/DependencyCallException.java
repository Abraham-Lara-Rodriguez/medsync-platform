package com.medsync.appointmentservice.exception.custom;

public class DependencyCallException extends RuntimeException {

    public enum Dependency { PATIENT, DOCTOR }

    public enum Reason { UNAVAILABLE, TIMEOUT, UNEXPECTED_RESPONSE, ACCESS_DENIED }

    private final Dependency dependency;
    private final Reason reason;

    public DependencyCallException(Dependency dependency, Reason reason, Throwable cause) {
        super(dependency + " dependency failed: " + reason, cause);
        this.dependency = dependency;
        this.reason = reason;
    }

    public Dependency dependency() {
        return dependency;
    }

    public Reason reason() {
        return reason;
    }
}
