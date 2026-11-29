package com.healthconnect.payment.dto;

public record WebhookResponse(boolean accepted, boolean duplicate, String event) {}
