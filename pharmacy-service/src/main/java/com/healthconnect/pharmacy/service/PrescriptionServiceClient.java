package com.healthconnect.pharmacy.service;

import com.healthconnect.pharmacy.dto.PrescriptionDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PrescriptionServiceClient implements PrescriptionVerifier {

    private final RestClient restClient;

    public PrescriptionServiceClient(
            RestClient.Builder builder,
            @Value("${pharmacy.prescription-service-url}") String prescriptionServiceUrl) {
        this.restClient = builder.baseUrl(prescriptionServiceUrl).build();
    }

    @Override
    public PrescriptionDetails getPrescription(Long prescriptionId) {
        try {
            return restClient.get()
                    .uri("/api/prescriptions/{id}", prescriptionId)
                    .retrieve()
                    .body(PrescriptionDetails.class);
        } catch (RestClientException exception) {
            throw new IllegalStateException("Prescription service could not verify the prescription.", exception);
        }
    }
}
