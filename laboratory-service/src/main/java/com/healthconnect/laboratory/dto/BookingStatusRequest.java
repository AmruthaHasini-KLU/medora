package com.healthconnect.laboratory.dto;

import jakarta.validation.constraints.NotBlank;

public record BookingStatusRequest(@NotBlank String status) {}
