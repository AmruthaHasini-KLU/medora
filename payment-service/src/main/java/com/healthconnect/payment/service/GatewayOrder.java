package com.healthconnect.payment.service;

public record GatewayOrder(String orderId, long amountMinor, String currency) {}
