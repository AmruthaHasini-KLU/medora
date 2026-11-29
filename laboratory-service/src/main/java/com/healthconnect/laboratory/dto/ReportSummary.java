package com.healthconnect.laboratory.dto;

import java.time.LocalDateTime;

public record ReportSummary(
        Long reportId,
        Long bookingId,
        Long testId,
        String testName,
        String fileName,
        String contentType,
        String resultSummary,
        LocalDateTime uploadedAt
) {}
