package com.healthconnect.payment.service;

public interface RazorpayGateway {
    GatewayOrder createOrder(long amountMinor, String currency, String receipt);
    GatewayPayment fetchPayment(String paymentId);
    GatewayRefund refundPayment(String paymentId, long amountMinor, String receipt);
    boolean verifyPaymentSignature(String orderId, String paymentId, String signature);
    boolean verifyWebhookSignature(String rawBody, String signature);
    String getKeyId();
}
