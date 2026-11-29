package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.PractitionerDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class PractitionerServiceClient {

    private final RestClient restClient;

    public PractitionerServiceClient(
            RestClient.Builder builder,
            @Value("${payment.services.practitioner-url}") String serviceUrl) {
        this.restClient = builder.baseUrl(serviceUrl).build();
    }

    public PractitionerDetails getPractitioner(Long practitionerId, String token) {
        PractitionerDetails result = ServiceCallErrors.call("Practitioner",
                () -> restClient.get()
                        .uri("/api/practitioners/{id}", practitionerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(PractitionerDetails.class));
        if (result == null || !practitionerId.equals(result.practitionerId())
                || !Double.isFinite(result.consultationFee()) || result.consultationFee() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Practitioner service returned invalid consultation details.");
        }
        return result;
    }
}
