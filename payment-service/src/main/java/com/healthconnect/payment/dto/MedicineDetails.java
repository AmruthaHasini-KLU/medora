package com.healthconnect.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MedicineDetails(
        Long medicineId,
        String medicineName,
        String genericName,
        String brandName,
        BigDecimal unitPrice,
        int availableStock,
        boolean requiresPrescription,
        String availabilityStatus
) {}
