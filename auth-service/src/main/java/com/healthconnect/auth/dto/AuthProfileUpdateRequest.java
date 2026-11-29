package com.healthconnect.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthProfileUpdateRequest(
        @NotBlank @Size(min = 2, max = 100) String name,
        @Size(max = 32) String phone) {
}
