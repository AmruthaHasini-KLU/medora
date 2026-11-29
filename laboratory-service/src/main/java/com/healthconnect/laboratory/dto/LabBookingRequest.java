package com.healthconnect.laboratory.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record LabBookingRequest(
        @NotNull Long testId,
        boolean homeCollection,
        @Size(max = 1000) String collectionAddress,
        LocalDateTime preferredCollectionAt,
        Long appointmentId
) {}
