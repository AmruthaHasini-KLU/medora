package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.PatientDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class PatientServiceClient {

    private final RestClient restClient;

    public PatientServiceClient(
            RestClient.Builder builder,
            @Value("${payment.services.patient-url}") String serviceUrl) {
        this.restClient = builder.baseUrl(serviceUrl).build();
    }

    public PatientDetails getPatient(Long patientId, String token) {
        PatientDetails result = ServiceCallErrors.call("Patient",
                () -> restClient.get()
                        .uri("/api/patients/{id}", patientId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(PatientDetails.class));
        if (result == null || !patientId.equals(result.patientId())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Patient service returned invalid patient details.");
        }
        return result;
    }
}
