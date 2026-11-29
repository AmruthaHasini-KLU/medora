package com.healthconnect.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrescriptionDetails(Long prescriptionId, Long appointmentId, String medicationDetails) {}
