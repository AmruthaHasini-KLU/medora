package com.healthconnect.payment.service;

import com.healthconnect.payment.entity.*;
import com.healthconnect.payment.repository.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RefundPersistence {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final PaymentTransactionRepository transactionRepository;

    public RefundPersistence(
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            PaymentTransactionRepository transactionRepository) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public RefundPreparation prepare(
            Long paymentId, String idempotencyKey, BigDecimal requestedAmount, String reason) {
        BillingService.validateIdempotencyKey(idempotencyKey);
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        var existing = refundRepository.findByPayment_PaymentIdAndIdempotencyKey(paymentId, idempotencyKey);
        if (existing.isPresent()) {
            Refund refund = existing.get();
            if (requestedAmount != null && refund.getAmount().compareTo(requestedAmount) != 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This idempotency key was already used for a different refund amount.");
            }
            if (refund.getGatewayRefundId() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This refund is still being reconciled; do not retry with a new key.");
            }
            return new RefundPreparation(refund, true);
        }
        if (!EnumSet.of(PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED)
                .contains(payment.getPaymentStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only captured payments can be refunded.");
        }

        BigDecimal reservedRefunds = refundRepository.findByPayment_PaymentId(paymentId).stream()
                .filter(refund -> refund.getRefundStatus() != RefundStatus.FAILED)
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = payment.getAmount().subtract(reservedRefunds).setScale(2);
        BigDecimal refundAmount = requestedAmount == null ? remaining : requestedAmount.setScale(2);
        if (refundAmount.signum() <= 0 || refundAmount.compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Refund amount exceeds the remaining refundable balance.");
        }

        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(refundAmount);
        refund.setRefundStatus(RefundStatus.PENDING);
        refund.setIdempotencyKey(idempotencyKey);
        refund.setReason(reason);
        refund.setCreatedAt(LocalDateTime.now());
        refund.setUpdatedAt(refund.getCreatedAt());
        return new RefundPreparation(refundRepository.saveAndFlush(refund), false);
    }

    @Transactional
    public Refund attachGatewayRefund(Long refundId, GatewayRefund gatewayRefund) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Refund not found."));
        long expectedAmount = refund.getAmount().movePointRight(2).longValueExact();
        if (gatewayRefund == null || gatewayRefund.refundId() == null
                || gatewayRefund.amountMinor() != expectedAmount) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Razorpay returned refund details that do not match the request.");
        }
        refund.setGatewayRefundId(gatewayRefund.refundId());
        refund.setRefundStatus(mapStatus(gatewayRefund.status()));
        refund.setUpdatedAt(LocalDateTime.now());
        refund = refundRepository.save(refund);
        updatePaymentAndInvoice(refund.getPayment());
        record(refund.getPayment(), TransactionType.REFUND_CREATED, null,
                gatewayRefund.refundId(), "Refund submitted to Razorpay.");
        if (refund.getRefundStatus() == RefundStatus.PROCESSED) {
            record(refund.getPayment(), TransactionType.REFUND_PROCESSED, null,
                    gatewayRefund.refundId(), "Refund processed by Razorpay.");
        }
        return refund;
    }

    @Transactional
    public Refund applyWebhookRefund(
            Long refundId, String gatewayRefundId, String status, String eventId) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Refund not found."));
        if (refund.getGatewayRefundId() != null
                && !refund.getGatewayRefundId().equals(gatewayRefundId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Razorpay refund ID does not match the stored refund.");
        }
        refund.setGatewayRefundId(gatewayRefundId);
        refund.setRefundStatus(mapStatus(status));
        refund.setUpdatedAt(LocalDateTime.now());
        refund = refundRepository.save(refund);
        updatePaymentAndInvoice(refund.getPayment());
        TransactionType type = refund.getRefundStatus() == RefundStatus.PROCESSED
                ? TransactionType.REFUND_PROCESSED
                : refund.getRefundStatus() == RefundStatus.FAILED
                    ? TransactionType.REFUND_FAILED : TransactionType.WEBHOOK_RECEIVED;
        recordIfNew(refund.getPayment(), type, eventId, gatewayRefundId,
                "Refund status received from verified webhook.");
        return refund;
    }

    public Refund findByGatewayRefundId(String gatewayRefundId) {
        return refundRepository.findByGatewayRefundId(gatewayRefundId).orElse(null);
    }

    @Transactional(readOnly = true)
    public Refund findById(Long refundId) {
        return refundRepository.findById(refundId).orElse(null);
    }

    private void updatePaymentAndInvoice(Payment payment) {
        List<Refund> refunds = refundRepository.findByPayment_PaymentId(payment.getPaymentId());
        BigDecimal processed = refunds.stream()
                .filter(refund -> refund.getRefundStatus() == RefundStatus.PROCESSED)
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean pending = refunds.stream()
                .anyMatch(refund -> refund.getRefundStatus() == RefundStatus.PENDING);
        if (pending) {
            payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            payment.getInvoice().setInvoiceStatus(InvoiceStatus.PAID);
        } else if (processed.signum() == 0) {
            payment.setPaymentStatus(PaymentStatus.PAID);
            payment.getInvoice().setInvoiceStatus(InvoiceStatus.PAID);
        } else if (processed.compareTo(payment.getAmount()) >= 0) {
            payment.setPaymentStatus(PaymentStatus.REFUNDED);
            payment.getInvoice().setInvoiceStatus(InvoiceStatus.REFUNDED);
        } else {
            payment.setPaymentStatus(PaymentStatus.PARTIALLY_REFUNDED);
            payment.getInvoice().setInvoiceStatus(InvoiceStatus.PARTIALLY_REFUNDED);
        }
        payment.setUpdatedAt(LocalDateTime.now());
    }

    private void record(
            Payment payment, TransactionType type, String eventId, String reference, String details) {
        recordIfNew(payment, type, eventId, reference, details);
    }

    private void recordIfNew(
            Payment payment, TransactionType type, String eventId, String reference, String details) {
        if (eventId != null && transactionRepository.existsByGatewayEventId(eventId)) {
            return;
        }
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setPayment(payment);
        transaction.setGatewayEventId(eventId);
        transaction.setGatewayReference(reference);
        transaction.setTransactionType(type);
        transaction.setDetails(details);
        transaction.setCreatedAt(LocalDateTime.now());
        transactionRepository.save(transaction);
    }

    private static RefundStatus mapStatus(String status) {
        if ("processed".equalsIgnoreCase(status)) {
            return RefundStatus.PROCESSED;
        }
        if ("failed".equalsIgnoreCase(status)) {
            return RefundStatus.FAILED;
        }
        return RefundStatus.PENDING;
    }
}
