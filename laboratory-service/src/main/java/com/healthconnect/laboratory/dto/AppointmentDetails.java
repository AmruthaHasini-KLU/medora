package com.healthconnect.laboratory.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AppointmentDetails(Long appointmentId, String patientId, String practitionerId) {}
