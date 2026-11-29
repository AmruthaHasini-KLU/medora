package com.healthconnect.laboratory.dto;

import java.time.LocalDateTime;

public record LaboratoryResponse(
        Long labId,
        String labName,
        String address,
        String phone,
        String email,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
