package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.LabBookingVerification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class LaboratoryServiceClient {

    private final RestClient restClient;

    public LaboratoryServiceClient(
            RestClient.Builder builder,
            @Value("${payment.services.laboratory-url}") String serviceUrl) {
        this.restClient = builder.baseUrl(serviceUrl).build();
    }

    public LabBookingVerification verifyBooking(Long bookingId, String token) {
        LabBookingVerification result = ServiceCallErrors.call("Laboratory",
                () -> restClient.get()
                        .uri("/api/laboratory/bookings/{id}/verification", bookingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(LabBookingVerification.class));
        if (result == null || !bookingId.equals(result.bookingId())
                || result.price() == null || result.price().signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Laboratory service returned invalid booking details.");
        }
        return result;
    }
}
