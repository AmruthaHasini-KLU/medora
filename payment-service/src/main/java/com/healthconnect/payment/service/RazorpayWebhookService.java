package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.WebhookResponse;
import com.healthconnect.payment.entity.Payment;
import com.healthconnect.payment.entity.Refund;
import com.healthconnect.payment.repository.PaymentRepository;
import com.healthconnect.payment.repository.PaymentTransactionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RazorpayWebhookService {

    private final RazorpayGateway razorpayGateway;
    private final PaymentTransactionRepository transactionRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentStatusService paymentStatusService;
    private final RefundPersistence refundPersistence;

    public RazorpayWebhookService(
            RazorpayGateway razorpayGateway,
            PaymentTransactionRepository transactionRepository,
            PaymentRepository paymentRepository,
            PaymentStatusService paymentStatusService,
            RefundPersistence refundPersistence) {
        this.razorpayGateway = razorpayGateway;
        this.transactionRepository = transactionRepository;
        this.paymentRepository = paymentRepository;
        this.paymentStatusService = paymentStatusService;
        this.refundPersistence = refundPersistence;
    }

    public WebhookResponse process(String rawBody, String signature, String eventId) {
        if (rawBody == null || rawBody.isBlank() || rawBody.length() > 1_000_000
                || signature == null || signature.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Webhook body and signature are required.");
        }
        if (!razorpayGateway.verifyWebhookSignature(rawBody, signature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Razorpay webhook signature is invalid.");
        }
        String dedupeId = eventId == null || eventId.isBlank() ? sha256(rawBody) : eventId.trim();
        if (dedupeId.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Webhook event identifier is invalid.");
        }
        if (transactionRepository.existsByGatewayEventId(dedupeId)) {
            return new WebhookResponse(true, true, null);
        }

        final JSONObject body;
        try {
            body = new JSONObject(rawBody);
        } catch (JSONException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Webhook body is not valid JSON.", exception);
        }
        String event = body.optString("event", "");
        switch (event) {
            case "payment.captured" -> processPayment(body, dedupeId, event, "captured");
            case "payment.failed" -> processPayment(body, dedupeId, event, "failed");
            case "payment.authorized" -> processPayment(body, dedupeId, event, "authorized");
            case "refund.processed", "refund.failed" -> processRefund(body, dedupeId, event);
            default -> {
                return new WebhookResponse(true, false, event);
            }
        }
        return new WebhookResponse(true, false, event);
    }

    private void processPayment(JSONObject body, String eventId, String event, String expectedStatus) {
        JSONObject entity = body.optJSONObject("payload") == null
                ? null : body.getJSONObject("payload").optJSONObject("payment") == null
                    ? null : body.getJSONObject("payload").getJSONObject("payment").optJSONObject("entity");
        if (entity == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Payment webhook has no payment entity.");
        }
        GatewayPayment gatewayPayment = new GatewayPayment(
                entity.optString("id", null),
                entity.optString("order_id", null),
                entity.optLong("amount", -1),
                entity.optString("currency", null),
                entity.optString("status", expectedStatus),
                entity.optString("method", null));
        if (!expectedStatus.equals(gatewayPayment.status())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Payment webhook event and payment status do not match.");
        }
        if (gatewayPayment.orderId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Payment webhook has no associated order.");
        }
        Payment payment = paymentRepository.findByGatewayOrderId(gatewayPayment.orderId()).orElse(null);
        if (payment == null) {
            return;
        }
        String details = "Verified Razorpay webhook: " + event;
        switch (expectedStatus) {
            case "captured" -> paymentStatusService.captured(
                    payment.getPaymentId(), gatewayPayment, eventId, details);
            case "failed" -> paymentStatusService.failed(
                    payment.getPaymentId(), gatewayPayment, eventId, details);
            case "authorized" -> paymentStatusService.authorized(
                    payment.getPaymentId(), gatewayPayment, eventId, details);
            default -> throw new IllegalStateException("Unsupported payment webhook status.");
        }
    }

    private void processRefund(JSONObject body, String eventId, String event) {
        JSONObject payload = body.optJSONObject("payload");
        JSONObject refundSection = payload == null ? null : payload.optJSONObject("refund");
        JSONObject entity = refundSection == null ? null : refundSection.optJSONObject("entity");
        if (entity == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Refund webhook has no refund entity.");
        }
        String gatewayRefundId = entity.optString("id", null);
        Refund refund = gatewayRefundId == null ? null
                : refundPersistence.findByGatewayRefundId(gatewayRefundId);
        if (refund == null) {
            JSONObject notes = entity.optJSONObject("notes");
            String receipt = notes == null ? null : notes.optString("receipt", null);
            if (receipt != null && receipt.startsWith("MEDREF-")) {
                try {
                    refund = refundPersistence.findById(Long.parseLong(receipt.substring(7)));
                } catch (NumberFormatException ignored) {
                    refund = null;
                }
            }
        }
        if (refund == null) {
            return;
        }
        String gatewayPaymentId = entity.optString("payment_id", null);
        long amount = entity.optLong("amount", -1);
        if (!refund.getPayment().getGatewayPaymentId().equals(gatewayPaymentId)
                || refund.getAmount().movePointRight(2).longValueExact() != amount) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund webhook does not match the stored refund.");
        }
        String expectedStatus = event.endsWith(".processed") ? "processed" : "failed";
        String status = entity.optString("status", expectedStatus);
        if (!expectedStatus.equals(status.toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Refund webhook event and refund status do not match.");
        }
        refundPersistence.applyWebhookRefund(refund.getRefundId(),
                gatewayRefundId, status, eventId);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}
