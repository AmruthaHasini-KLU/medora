package com.healthconnect.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PractitionerDetails(Long practitionerId, String name, double consultationFee) {}
