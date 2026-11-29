package com.healthconnect.payment.service;

public record GatewayRefund(String refundId, long amountMinor, String status) {}
