package com.healthconnect.payment.service;

import com.healthconnect.payment.entity.*;
import com.healthconnect.payment.repository.PaymentRepository;
import com.healthconnect.payment.repository.PaymentTransactionRepository;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentStatusService {

    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final String invoicePrefix;

    public PaymentStatusService(
            PaymentRepository paymentRepository,
            PaymentTransactionRepository transactionRepository,
            @Value("${payment.invoice-prefix}") String invoicePrefix) {
        this.paymentRepository = paymentRepository;
        this.transactionRepository = transactionRepository;
        this.invoicePrefix = invoicePrefix;
    }

    @Transactional
    public Payment captured(
            Long paymentId, GatewayPayment gatewayPayment, String eventId, String details) {
        Payment payment = getForUpdate(paymentId);
        validateGatewayPayment(payment, gatewayPayment);
        if (payment.getPaymentStatus() == PaymentStatus.PAID) {
            if (!gatewayPayment.paymentId().equals(payment.getGatewayPaymentId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A different gateway payment is already recorded for this order.");
            }
            recordIfNew(payment, TransactionType.PAYMENT_CAPTURED, eventId,
                    gatewayPayment.paymentId(), details);
            return payment;
        }
        if (payment.getPaymentStatus() == PaymentStatus.REFUNDED
                || payment.getPaymentStatus() == PaymentStatus.REFUND_PENDING
                || payment.getPaymentStatus() == PaymentStatus.PARTIALLY_REFUNDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A refunded payment cannot be captured again.");
        }
        Invoice invoice = payment.getInvoice();
        if (invoice.getInvoiceStatus() != InvoiceStatus.PENDING
                && invoice.getInvoiceStatus() != InvoiceStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The invoice is not payable.");
        }
        payment.setGatewayPaymentId(gatewayPayment.paymentId());
        payment.setPaymentMethod(gatewayPayment.method() == null ? "RAZORPAY" : gatewayPayment.method());
        payment.setPaymentStatus(PaymentStatus.PAID);
        payment.setUpdatedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);
        invoice.setInvoiceStatus(InvoiceStatus.PAID);
        if (invoice.getInvoiceNumber() == null) {
            invoice.setInvoiceNumber(String.format(Locale.ROOT, "%s-%d-%08d",
                    invoicePrefix, Year.now().getValue(), invoice.getInvoiceId()));
        }
        invoice.setInvoiceDate(LocalDateTime.now());
        recordIfNew(payment, TransactionType.PAYMENT_CAPTURED, eventId,
                gatewayPayment.paymentId(), details);
        return payment;
    }

    @Transactional
    public Payment failed(
            Long paymentId, GatewayPayment gatewayPayment, String eventId, String details) {
        Payment payment = getForUpdate(paymentId);
        validateGatewayPayment(payment, gatewayPayment);
        if (payment.getPaymentStatus() == PaymentStatus.PAID) {
            return payment;
        }
        payment.setGatewayPaymentId(gatewayPayment.paymentId());
        payment.setPaymentStatus(PaymentStatus.FAILED);
        payment.setPaymentMethod(gatewayPayment.method() == null ? "RAZORPAY" : gatewayPayment.method());
        payment.setUpdatedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);
        recordIfNew(payment, TransactionType.PAYMENT_FAILED, eventId,
                gatewayPayment.paymentId(), details);
        return payment;
    }

    @Transactional
    public Payment authorized(Long paymentId, GatewayPayment gatewayPayment, String eventId, String details) {
        Payment payment = getForUpdate(paymentId);
        validateGatewayPayment(payment, gatewayPayment);
        if (payment.getPaymentStatus() == PaymentStatus.PENDING) {
            payment.setGatewayPaymentId(gatewayPayment.paymentId());
            payment.setPaymentMethod(gatewayPayment.method() == null ? "RAZORPAY" : gatewayPayment.method());
            payment.setUpdatedAt(LocalDateTime.now());
            payment = paymentRepository.save(payment);
            recordIfNew(payment, TransactionType.PAYMENT_AUTHORIZED, eventId,
                    gatewayPayment.paymentId(), details);
        }
        return payment;
    }

    private Payment getForUpdate(Long paymentId) {
        return paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
    }

    private void validateGatewayPayment(Payment payment, GatewayPayment gatewayPayment) {
        long expectedAmount = payment.getAmount().movePointRight(2).longValueExact();
        if (gatewayPayment == null
                || payment.getGatewayOrderId() == null
                || !payment.getGatewayOrderId().equals(gatewayPayment.orderId())
                || expectedAmount != gatewayPayment.amountMinor()
                || !payment.getCurrency().equalsIgnoreCase(gatewayPayment.currency())
                || gatewayPayment.paymentId() == null || gatewayPayment.paymentId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Razorpay payment details do not match the stored order.");
        }
        paymentRepository.findByGatewayPaymentId(gatewayPayment.paymentId())
                .filter(other -> !other.getPaymentId().equals(payment.getPaymentId()))
                .ifPresent(other -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "This Razorpay payment is already associated with another order.");
                });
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
}
