package com.healthconnect.pharmacy.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DispenseRequest(
        @NotNull Long medicineId,
        Long prescriptionId,
        @Positive int units
) {}
