package com.healthconnect.payment.service;

public record GatewayPayment(
        String paymentId,
        String orderId,
        long amountMinor,
        String currency,
        String status,
        String method
) {}
