package com.healthconnect.payment.service;

public class RazorpayGatewayUnavailableException extends RuntimeException {
    public RazorpayGatewayUnavailableException() {
        super("Razorpay is not configured. Set test-mode credentials before creating orders.");
    }
}
