package com.healthconnect.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AppointmentDetails(
        Long appointmentId,
        String patientId,
        String practitionerId,
        String status
) {}
