package com.healthconnect.laboratory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LabTestResponse(
        Long testId,
        Long labId,
        String labName,
        String testCode,
        String testName,
        String description,
        BigDecimal price,
        String sampleType,
        boolean homeCollectionAvailable,
        int turnaroundHours,
        boolean available,
        LocalDateTime updatedAt
) {}
