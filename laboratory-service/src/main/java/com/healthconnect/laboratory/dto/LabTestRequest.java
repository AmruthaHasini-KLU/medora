package com.healthconnect.laboratory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record LabTestRequest(
        @NotNull Long labId,
        @NotBlank @Size(max = 100) String testCode,
        @NotBlank @Size(max = 255) String testName,
        @Size(max = 2000) String description,
        @NotNull @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @NotBlank @Size(max = 100) String sampleType,
        boolean homeCollectionAvailable,
        @Min(1) int turnaroundHours,
        boolean available
) {}
