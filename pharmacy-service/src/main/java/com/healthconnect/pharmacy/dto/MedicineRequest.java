package com.healthconnect.pharmacy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record MedicineRequest(
        @NotBlank @Size(max = 255) String medicineName,
        @NotBlank @Size(max = 255) String genericName,
        @Size(max = 255) String brandName,
        @Size(max = 255) String category,
        @Size(max = 2000) String description,
        @Size(max = 255) String strength,
        @Size(max = 255) String dosageForm,
        @Size(max = 255) String manufacturer,
        @NotNull @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal unitPrice,
        @Min(0) int minimumStock,
        @NotNull Boolean requiresPrescription
) {}
