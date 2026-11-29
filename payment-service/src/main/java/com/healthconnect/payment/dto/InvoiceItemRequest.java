package com.healthconnect.payment.dto;

import com.healthconnect.payment.entity.ItemType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record InvoiceItemRequest(
        @NotNull ItemType itemType,
        @NotNull @Positive Long referenceId,
        @Min(1) @Max(100) int quantity,
        @Positive Long prescriptionId
) {}
