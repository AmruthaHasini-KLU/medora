package com.healthconnect.practitioner.dto;

public record PractitionerDirectoryResponse(
        Long practitionerId,
        String name,
        String specialization,
        double consultationFee,
        String availabilityStatus) {
}
