package com.healthconnect.laboratory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LabBookingResponse(
        Long bookingId,
        Long testId,
        String testName,
        String sampleType,
        String patientUsername,
        Long appointmentId,
        BigDecimal price,
        boolean homeCollection,
        String collectionAddress,
        LocalDateTime preferredCollectionAt,
        String trackingCode,
        String status,
        LocalDateTime bookedAt,
        LocalDateTime updatedAt
) {}
