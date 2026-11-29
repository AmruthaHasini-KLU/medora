package com.healthconnect.pharmacy.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrescriptionDetails(Long prescriptionId, String medicationDetails) {}
