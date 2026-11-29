package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.AppointmentDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class AppointmentServiceClient {

    private final RestClient restClient;

    public AppointmentServiceClient(
            RestClient.Builder builder,
            @Value("${payment.services.appointment-url}") String serviceUrl) {
        this.restClient = builder.baseUrl(serviceUrl).build();
    }

    public AppointmentDetails getAppointment(Long appointmentId, String token) {
        AppointmentDetails result = ServiceCallErrors.call("Appointment",
                () -> restClient.get()
                        .uri("/api/appointments/{id}", appointmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .retrieve()
                        .body(AppointmentDetails.class));
        if (result == null || result.appointmentId() == null
                || !appointmentId.equals(result.appointmentId())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Appointment service returned invalid appointment details.");
        }
        return result;
    }
}
