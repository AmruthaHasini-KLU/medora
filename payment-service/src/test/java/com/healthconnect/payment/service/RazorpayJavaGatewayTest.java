package com.healthconnect.payment.service;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RazorpayJavaGatewayTest {

    @Test
    void sdkSignatureVerificationAcceptsOnlyExpectedPaymentAndWebhookDigests() throws Exception {
        String keySecret = "razorpay-test-key-secret";
        String webhookSecret = "razorpay-test-webhook-secret";
        RazorpayJavaGateway gateway = new RazorpayJavaGateway(
                "rzp_test_public", keySecret, webhookSecret);

        String paymentId = "pay_test_123";
        String orderId = "order_test_456";
        String paymentSignature = hmac(orderId + "|" + paymentId, keySecret);
        assertTrue(gateway.verifyPaymentSignature(orderId, paymentId, paymentSignature));
        assertFalse(gateway.verifyPaymentSignature(orderId, paymentId, "not-a-signature"));

        String body = "{\"event\":\"payment.captured\"}";
        String webhookSignature = hmac(body, webhookSecret);
        assertTrue(gateway.verifyWebhookSignature(body, webhookSignature));
        assertFalse(gateway.verifyWebhookSignature(body, "not-a-signature"));
    }

    private static String hmac(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
