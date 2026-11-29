package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.CreateOrderRequest;
import com.healthconnect.payment.dto.PaymentOrderResponse;
import com.healthconnect.payment.entity.Payment;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class PaymentOrderService {

    private final PaymentOrderPersistence persistence;
    private final RazorpayGateway razorpayGateway;

    public PaymentOrderService(
            PaymentOrderPersistence persistence,
            RazorpayGateway razorpayGateway) {
        this.persistence = persistence;
        this.razorpayGateway = razorpayGateway;
    }

    public PaymentOrderResponse createOrder(
            CreateOrderRequest request, String patientId, String idempotencyKey, String token) {
        BillingService.validateIdempotencyKey(idempotencyKey);
        Payment payment = persistence.prepareOrder(
                request.invoiceId(), patientId, idempotencyKey, token);
        if (payment.getGatewayOrderId() != null) {
            return toResponse(payment);
        }

        long amountMinor;
        try {
            amountMinor = payment.getAmount().movePointRight(2).longValueExact();
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Invoice amount cannot be represented in Razorpay minor units.", exception);
        }
        String receipt = "MEDPAY-" + payment.getPaymentId();
        GatewayOrder gatewayOrder = razorpayGateway.createOrder(amountMinor, payment.getCurrency(), receipt);
        if (gatewayOrder == null || gatewayOrder.orderId() == null || gatewayOrder.orderId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Razorpay returned an invalid order response.");
        }
        Payment saved = persistence.attachGatewayOrder(payment.getPaymentId(),
                gatewayOrder.orderId(), gatewayOrder.amountMinor(), gatewayOrder.currency());
        return toResponse(saved);
    }

    private PaymentOrderResponse toResponse(Payment payment) {
        if (payment.getGatewayOrderId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The gateway order is not yet available; contact the administrator before retrying.");
        }
        long amountMinor = payment.getAmount().movePointRight(2).longValueExact();
        return new PaymentOrderResponse(payment.getPaymentId(),
                payment.getInvoice().getInvoiceId(), payment.getGatewayOrderId(),
                amountMinor, payment.getAmount(), payment.getCurrency(),
                razorpayGateway.getKeyId(), payment.getPaymentStatus().name());
    }
}
