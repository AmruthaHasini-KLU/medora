package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.MedicineDetails;
import com.healthconnect.payment.dto.PrescriptionDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class PharmacyServiceClient {

    private final RestClient restClient;
    private final RestClient prescriptionRestClient;

    public PharmacyServiceClient(
            RestClient.Builder builder,
            @Value("${payment.services.pharmacy-url}") String serviceUrl,
            @Value("${payment.services.prescription-url}") String prescriptionServiceUrl) {
        this.restClient = builder.baseUrl(serviceUrl).build();
        this.prescriptionRestClient = builder.baseUrl(prescriptionServiceUrl).build();
    }

    public MedicineDetails getMedicine(Long medicineId, String token) {
        MedicineDetails result = ServiceCallErrors.call("Pharmacy",
                () -> restClient.get()
                        .uri("/api/pharmacy/medicines/{id}", medicineId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(MedicineDetails.class));
        if (result == null || !medicineId.equals(result.medicineId())
                || result.unitPrice() == null || result.unitPrice().signum() < 0
                || result.availableStock() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Pharmacy service returned invalid medicine details.");
        }
        return result;
    }

    public PrescriptionDetails getPrescription(Long prescriptionId, String token) {
        PrescriptionDetails result = ServiceCallErrors.call("Prescription",
                () -> prescriptionRestClient.get()
                        .uri("/api/prescriptions/{id}", prescriptionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(PrescriptionDetails.class));
        if (result == null || !prescriptionId.equals(result.prescriptionId())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Prescription service returned invalid prescription details.");
        }
        return result;
    }
}
