package com.healthconnect.laboratory.service;

import com.healthconnect.laboratory.dto.AppointmentDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AppointmentClient {

    private final RestClient restClient;

    public AppointmentClient(
            RestClient.Builder builder,
            @Value("${laboratory.appointment-service-url}") String appointmentServiceUrl) {
        this.restClient = builder.baseUrl(appointmentServiceUrl).build();
    }

    public AppointmentDetails getAppointment(Long appointmentId, String authorization) {
        try {
            AppointmentDetails appointment = restClient.get()
                    .uri("/api/appointments/{appointmentId}", appointmentId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(AppointmentDetails.class);
            if (appointment == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Appointment service returned no appointment details.");
            }
            return appointment;
        } catch (HttpClientErrorException exception) {
            throw new ResponseStatusException(exception.getStatusCode(),
                    "Appointment access could not be verified.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Appointment service could not verify the appointment.", exception);
        }
    }
}
