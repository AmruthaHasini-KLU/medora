package com.healthconnect.payment.controller;

import com.healthconnect.payment.dto.*;
import com.healthconnect.payment.service.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final BillingService billingService;
    private final PaymentOrderService paymentOrderService;
    private final PaymentService paymentService;
    private final RefundService refundService;
    private final RazorpayWebhookService webhookService;

    public PaymentController(
            BillingService billingService,
            PaymentOrderService paymentOrderService,
            PaymentService paymentService,
            RefundService refundService,
            RazorpayWebhookService webhookService) {
        this.billingService = billingService;
        this.paymentOrderService = paymentOrderService;
        this.paymentService = paymentService;
        this.refundService = refundService;
        this.webhookService = webhookService;
    }

    @PostMapping("/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse createInvoice(
            @Valid @RequestBody InvoiceRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            Authentication authentication) {
        return billingService.createInvoice(request, authentication.getName(),
                idempotencyKey, token(authorization));
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentOrderResponse createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            Authentication authentication) {
        return paymentOrderService.createOrder(request, authentication.getName(),
                idempotencyKey, token(authorization));
    }

    @PostMapping("/verify")
    public PaymentResponse verifyPayment(
            @Valid @RequestBody PaymentVerificationRequest request,
            Authentication authentication) {
        return paymentService.verify(request, authentication.getName());
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse getPayment(
            @PathVariable Long paymentId, Authentication authentication) {
        return paymentService.getPayment(paymentId, authentication.getName(), isAdmin(authentication));
    }

    @GetMapping("/me")
    public List<PaymentResponse> getMyPayments(Authentication authentication) {
        return paymentService.getPatientPayments(authentication.getName());
    }

    @GetMapping("/status/{paymentId}")
    public PaymentResponse getPaymentStatus(
            @PathVariable Long paymentId, Authentication authentication) {
        return paymentService.getPayment(paymentId, authentication.getName(), isAdmin(authentication));
    }

    @PostMapping("/{paymentId}/refund")
    public RefundResponse refund(
            @PathVariable Long paymentId,
            @Valid @RequestBody(required = false) RefundRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return refundService.refund(paymentId, request, idempotencyKey);
    }

    @PostMapping(value = "/webhook", consumes = MediaType.APPLICATION_JSON_VALUE)
    public WebhookResponse webhook(
            @RequestBody String rawBody,
            @RequestHeader("X-Razorpay-Signature") String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId) {
        return webhookService.process(rawBody, signature, eventId);
    }

    private static String token(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.length() <= 7) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "A bearer access token is required.");
        }
        return authorization.substring(7);
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
