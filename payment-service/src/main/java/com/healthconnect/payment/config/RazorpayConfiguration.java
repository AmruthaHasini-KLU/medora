package com.healthconnect.payment.config;

import com.healthconnect.payment.service.RazorpayGateway;
import com.healthconnect.payment.service.RazorpayGatewayUnavailableException;
import com.healthconnect.payment.service.RazorpayJavaGateway;
import com.healthconnect.payment.service.GatewayOrder;
import com.healthconnect.payment.service.GatewayPayment;
import com.healthconnect.payment.service.GatewayRefund;
import com.razorpay.RazorpayException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RazorpayConfiguration {

    @Bean
    @ConditionalOnProperty(name = "payment.razorpay.enabled", havingValue = "true")
    RazorpayGateway razorpayGateway(
            @Value("${payment.razorpay.key-id}") String keyId,
            @Value("${payment.razorpay.key-secret}") String keySecret,
            @Value("${payment.razorpay.webhook-secret}") String webhookSecret) throws RazorpayException {
        if (keyId.isBlank() || keySecret.isBlank() || webhookSecret.isBlank()) {
            throw new IllegalStateException(
                    "Razorpay key ID, key secret, and webhook secret must all be configured.");
        }
        if (!keyId.startsWith("rzp_test_")) {
            throw new IllegalStateException(
                    "Payment service is restricted to Razorpay TEST mode keys.");
        }
        return new RazorpayJavaGateway(keyId, keySecret, webhookSecret);
    }

    @Bean
    @ConditionalOnProperty(name = "payment.razorpay.enabled", havingValue = "false", matchIfMissing = true)
    RazorpayGateway unavailableRazorpayGateway() {
        return new RazorpayGateway() {
            @Override
            public GatewayOrder createOrder(long amountMinor, String currency, String receipt) {
                throw new RazorpayGatewayUnavailableException();
            }

            @Override
            public GatewayPayment fetchPayment(String paymentId) {
                throw new RazorpayGatewayUnavailableException();
            }

            @Override
            public GatewayRefund refundPayment(String paymentId, long amountMinor, String receipt) {
                throw new RazorpayGatewayUnavailableException();
            }

            @Override
            public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) {
                throw new RazorpayGatewayUnavailableException();
            }

            @Override
            public boolean verifyWebhookSignature(String rawBody, String signature) {
                throw new RazorpayGatewayUnavailableException();
            }

            @Override
            public String getKeyId() {
                throw new RazorpayGatewayUnavailableException();
            }
        };
    }
}
