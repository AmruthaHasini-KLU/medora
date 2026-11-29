package com.healthconnect.laboratory.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LaboratoryRequest(
        @NotBlank @Size(max = 255) String labName,
        @NotBlank @Size(max = 1000) String address,
        @Size(max = 50) String phone,
        @Email @Size(max = 255) String email,
        boolean active
) {}
