package com.healthconnect.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
        @NotBlank @Email @Size(max = 254) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @Size(min = 2, max = 100) String name,
        @Size(max = 32) String phone,
        @Size(max = 16) String role) {
}
