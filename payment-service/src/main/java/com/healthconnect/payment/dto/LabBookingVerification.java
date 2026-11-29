package com.healthconnect.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LabBookingVerification(
        Long bookingId,
        Long testId,
        String testName,
        BigDecimal price,
        String patientUsername,
        String status,
        boolean payable
) {}
