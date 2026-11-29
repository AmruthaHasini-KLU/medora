package com.healthconnect.payment.service;

import com.healthconnect.payment.entity.*;
import com.healthconnect.payment.repository.*;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentOrderPersistence {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final BillingService billingService;

    public PaymentOrderPersistence(
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository transactionRepository,
            BillingService billingService) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.transactionRepository = transactionRepository;
        this.billingService = billingService;
    }

    @Transactional
    public Payment prepareOrder(
            Long invoiceId, String patientId, String idempotencyKey, String token) {
        BillingService.validateIdempotencyKey(idempotencyKey);
        var existingRequest = paymentRepository.findByPatientIdAndIdempotencyKey(patientId, idempotencyKey);
        if (existingRequest.isPresent()) {
            Payment existing = existingRequest.get();
            if (!invoiceId.equals(existing.getInvoice().getInvoiceId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This idempotency key was already used for a different payment.");
            }
            if (existing.getGatewayOrderId() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The payment order is still being reconciled; do not retry with a new key.");
            }
            return existing;
        }

        Invoice invoice = invoiceRepository.findByInvoiceIdAndPatientIdForUpdate(invoiceId, patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        if (invoice.getInvoiceStatus() != InvoiceStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending invoices can be paid.");
        }
        var activePayment = paymentRepository.findFirstByInvoice_InvoiceIdAndPaymentStatusOrderByCreatedAtDesc(
                invoiceId, PaymentStatus.PENDING);
        if (activePayment.isPresent()) {
            Payment existing = activePayment.get();
            if (existing.getGatewayOrderId() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The payment order is still being reconciled; do not create another order.");
            }
            return existing;
        }
        billingService.revalidateInvoice(invoice, patientId, token);
        if (invoice.getTotalAmount().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A zero-value invoice cannot be submitted to Razorpay.");
        }

        Payment payment = new Payment();
        payment.setPatientId(patientId);
        payment.setInvoice(invoice);
        payment.setAmount(invoice.getTotalAmount());
        payment.setCurrency(invoice.getCurrency());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setPaymentMethod("RAZORPAY");
        payment.setIdempotencyKey(idempotencyKey);
        payment.setCreatedAt(LocalDateTime.now());
        payment.setUpdatedAt(payment.getCreatedAt());
        return paymentRepository.saveAndFlush(payment);
    }

    @Transactional
    public Payment attachGatewayOrder(
            Long paymentId, String orderId, long amountMinor, String currency) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        if (payment.getGatewayOrderId() != null) {
            if (!payment.getGatewayOrderId().equals(orderId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A different gateway order is already associated with this payment.");
            }
            return payment;
        }
        if (payment.getPaymentStatus() != PaymentStatus.PENDING
                || amountMinor != payment.getAmount().movePointRight(2).longValueExact()
                || !payment.getCurrency().equals(currency)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Razorpay returned order details that do not match the invoice.");
        }
        payment.setGatewayOrderId(orderId);
        payment.setUpdatedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);
        recordTransaction(payment, TransactionType.ORDER_CREATED, null, orderId, "Gateway order created.");
        return payment;
    }

    private void recordTransaction(
            Payment payment, TransactionType type, String eventId, String reference, String details) {
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setPayment(payment);
        transaction.setTransactionType(type);
        transaction.setGatewayEventId(eventId);
        transaction.setGatewayReference(reference);
        transaction.setDetails(details);
        transaction.setCreatedAt(LocalDateTime.now());
        transactionRepository.save(transaction);
    }
}
