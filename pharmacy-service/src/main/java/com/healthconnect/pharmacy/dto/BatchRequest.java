package com.healthconnect.pharmacy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record BatchRequest(
        @NotBlank @Size(max = 255) String batchNumber,
        @NotNull LocalDate expiryDate,
        @Positive @Min(1) int quantity
) {}
