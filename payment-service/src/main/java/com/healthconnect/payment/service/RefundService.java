package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.RefundRequest;
import com.healthconnect.payment.dto.RefundResponse;
import com.healthconnect.payment.entity.Refund;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RefundService {

    private final RefundPersistence persistence;
    private final RazorpayGateway razorpayGateway;

    public RefundService(RefundPersistence persistence, RazorpayGateway razorpayGateway) {
        this.persistence = persistence;
        this.razorpayGateway = razorpayGateway;
    }

    public RefundResponse refund(
            Long paymentId, RefundRequest request, String idempotencyKey) {
        RefundPreparation preparation = persistence.prepare(paymentId, idempotencyKey,
                request == null ? null : request.amount(),
                request == null ? null : request.reason());
        Refund refund = preparation.refund();
        if (preparation.alreadySubmitted()) {
            return toResponse(refund);
        }
        long amountMinor;
        try {
            amountMinor = refund.getAmount().movePointRight(2).longValueExact();
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund amount cannot be represented in Razorpay minor units.", exception);
        }
        GatewayRefund gatewayRefund = razorpayGateway.refundPayment(
                refund.getPayment().getGatewayPaymentId(),
                amountMinor,
                "MEDREF-" + refund.getRefundId());
        return toResponse(persistence.attachGatewayRefund(refund.getRefundId(), gatewayRefund));
    }

    public static RefundResponse toResponse(Refund refund) {
        return new RefundResponse(refund.getRefundId(), refund.getPayment().getPaymentId(),
                refund.getGatewayRefundId(), refund.getAmount(), refund.getRefundStatus(),
                refund.getReason(), refund.getCreatedAt());
    }
}
