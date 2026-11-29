package com.healthconnect.payment.service;

import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Refund;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class RazorpayJavaGateway implements RazorpayGateway {

    private final RazorpayClient client;
    private final String keyId;
    private final String keySecret;
    private final String webhookSecret;

    public RazorpayJavaGateway(String keyId, String keySecret, String webhookSecret)
            throws RazorpayException {
        this.client = new RazorpayClient(keyId, keySecret);
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
    }

    @Override
    public GatewayOrder createOrder(long amountMinor, String currency, String receipt) {
        try {
            JSONObject request = new JSONObject()
                    .put("amount", amountMinor)
                    .put("currency", currency)
                    .put("receipt", receipt);
            Order order = client.orders.create(request);
            return new GatewayOrder(order.get("id").toString(),
                    numberValue(order.get("amount")), order.get("currency").toString());
        } catch (RazorpayException | org.json.JSONException exception) {
            throw gatewayFailure(exception);
        }
    }

    @Override
    public GatewayPayment fetchPayment(String paymentId) {
        try {
            Payment payment = client.payments.fetch(paymentId);
            return new GatewayPayment(
                    payment.get("id").toString(),
                    payment.get("order_id").toString(),
                    numberValue(payment.get("amount")),
                    payment.get("currency").toString(),
                    payment.get("status").toString(),
                    payment.get("method") == null ? null : payment.get("method").toString());
        } catch (RazorpayException | org.json.JSONException exception) {
            throw gatewayFailure(exception);
        }
    }

    @Override
    public GatewayRefund refundPayment(String paymentId, long amountMinor, String receipt) {
        try {
            JSONObject request = new JSONObject()
                    .put("amount", amountMinor)
                    .put("notes", new JSONObject().put("receipt", receipt));
            Refund refund = client.payments.refund(paymentId, request);
            return new GatewayRefund(refund.get("id").toString(),
                    numberValue(refund.get("amount")), refund.get("status").toString());
        } catch (RazorpayException | org.json.JSONException exception) {
            throw gatewayFailure(exception);
        }
    }

    @Override
    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) {
        try {
            JSONObject attributes = new JSONObject()
                    .put("razorpay_order_id", orderId)
                    .put("razorpay_payment_id", paymentId)
                    .put("razorpay_signature", signature);
            return Utils.verifyPaymentSignature(attributes, keySecret);
        } catch (RazorpayException | org.json.JSONException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Razorpay payment signature could not be verified.", exception);
        }
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signature) {
        try {
            return Utils.verifyWebhookSignature(rawBody, signature, webhookSecret);
        } catch (RazorpayException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Razorpay webhook signature could not be verified.", exception);
        }
    }

    @Override
    public String getKeyId() {
        return keyId;
    }

    private static long numberValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private static ResponseStatusException gatewayFailure(Exception exception) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Razorpay could not complete the payment operation.", exception);
    }
}
