package com.healthconnect.auth.dto;

public record UserResponse(Long id, String username, String name, String phone, String role) {
}
