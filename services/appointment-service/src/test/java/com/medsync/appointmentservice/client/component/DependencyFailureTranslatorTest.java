package com.medsync.appointmentservice.client.component;

import com.medsync.appointmentservice.exception.custom.DependencyCallException;
import com.medsync.appointmentservice.exception.custom.DependencyCallException.Dependency;
import com.medsync.appointmentservice.exception.custom.DependencyCallException.Reason;
import com.medsync.appointmentservice.exception.custom.DoctorNotFoundException;
import com.medsync.appointmentservice.exception.custom.PatientNotFoundException;
import feign.FeignException;
import feign.Request;
import feign.Response;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;

class DependencyFailureTranslatorTest {

    @Test
    void mapsNotFoundToTheRequestedResource() {
        FeignException notFound = remoteError(404);
        assertThat(DependencyFailureTranslator.translate(Dependency.PATIENT, notFound))
                .isInstanceOf(PatientNotFoundException.class).hasCause(notFound);
        assertThat(DependencyFailureTranslator.translate(Dependency.DOCTOR, notFound))
                .isInstanceOf(DoctorNotFoundException.class).hasCause(notFound);
    }

    @ParameterizedTest
    @EnumSource(Dependency.class)
    void classifiesTechnicalFailuresConsistently(Dependency dependency) {
        CircuitBreaker circuit = CircuitBreaker.ofDefaults(dependency.name());
        circuit.transitionToOpenState();
        assertFailure(dependency, CallNotPermittedException.createCallNotPermittedException(circuit), Reason.UNAVAILABLE);
        assertFailure(dependency, new ConnectException(), Reason.UNAVAILABLE);
        assertFailure(dependency, new ExecutionException(new SocketTimeoutException()), Reason.TIMEOUT);
        assertFailure(dependency, remoteError(503), Reason.UNAVAILABLE);
        assertFailure(dependency, remoteError(504), Reason.TIMEOUT);
        assertFailure(dependency, remoteError(403), Reason.ACCESS_DENIED);
        assertFailure(dependency, remoteError(500), Reason.UNEXPECTED_RESPONSE);
    }

    private void assertFailure(Dependency dependency, Throwable cause, Reason reason) {
        RuntimeException failure = DependencyFailureTranslator.translate(dependency, cause);
        assertThat(failure).isInstanceOfSatisfying(DependencyCallException.class, ex -> {
            assertThat(ex.dependency()).isEqualTo(dependency);
            assertThat(ex.reason()).isEqualTo(reason);
            assertThat(ex.getCause()).isSameAs(cause);
        });
    }

    private FeignException remoteError(int status) {
        Request request = Request.create(Request.HttpMethod.GET, "http://dependency/resource", Map.of(), null, null, null);
        return FeignException.errorStatus("lookup", Response.builder().request(request).status(status).build());
    }
}
