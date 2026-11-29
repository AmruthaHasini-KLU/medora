package com.healthconnect.laboratory.dto;

import java.math.BigDecimal;

public record BookingVerification(
        Long bookingId,
        Long testId,
        String testName,
        BigDecimal price,
        String patientUsername,
        String status,
        boolean payable
) {}
