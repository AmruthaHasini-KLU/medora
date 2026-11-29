package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.PaymentResponse;
import com.healthconnect.payment.dto.PaymentVerificationRequest;
import com.healthconnect.payment.entity.Payment;
import com.healthconnect.payment.entity.PaymentStatus;
import com.healthconnect.payment.repository.PaymentRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final RazorpayGateway razorpayGateway;
    private final PaymentStatusService paymentStatusService;

    public PaymentService(
            PaymentRepository paymentRepository,
            RazorpayGateway razorpayGateway,
            PaymentStatusService paymentStatusService) {
        this.paymentRepository = paymentRepository;
        this.razorpayGateway = razorpayGateway;
        this.paymentStatusService = paymentStatusService;
    }

    public PaymentResponse verify(
            PaymentVerificationRequest request, String patientId) {
        Payment payment = findAuthorizedPayment(request.paymentId(), patientId, false);
        if (!request.razorpayOrderId().equals(payment.getGatewayOrderId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The supplied Razorpay order does not match this payment.");
        }
        if (payment.getPaymentStatus() == PaymentStatus.PAID) {
            if (!request.razorpayPaymentId().equals(payment.getGatewayPaymentId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A different gateway payment is already recorded for this payment.");
            }
            return toResponse(payment);
        }
        if (payment.getPaymentStatus() == PaymentStatus.REFUNDED
                || payment.getPaymentStatus() == PaymentStatus.REFUND_PENDING
                || payment.getPaymentStatus() == PaymentStatus.PARTIALLY_REFUNDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment is no longer verifiable.");
        }
        if (!razorpayGateway.verifyPaymentSignature(
                payment.getGatewayOrderId(), request.razorpayPaymentId(), request.razorpaySignature())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Razorpay payment signature is invalid.");
        }

        GatewayPayment gatewayPayment = razorpayGateway.fetchPayment(request.razorpayPaymentId());
        if (gatewayPayment == null
                || !request.razorpayPaymentId().equals(gatewayPayment.paymentId())
                || !payment.getGatewayOrderId().equals(gatewayPayment.orderId())
                || gatewayPayment.status() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Razorpay returned payment details for a different order.");
        }
        String gatewayStatus = gatewayPayment.status().toLowerCase(java.util.Locale.ROOT);
        Payment updated = switch (gatewayStatus) {
            case "captured" -> paymentStatusService.captured(
                    payment.getPaymentId(), gatewayPayment, null, "Payment confirmed by API verification.");
            case "failed" -> paymentStatusService.failed(
                    payment.getPaymentId(), gatewayPayment, null, "Payment failure confirmed by API verification.");
            case "authorized" -> paymentStatusService.authorized(
                    payment.getPaymentId(), gatewayPayment, null,
                    "Payment is authorized but not yet captured.");
            default -> payment;
        };
        return toResponse(updated);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(Long paymentId, String patientId, boolean isAdmin) {
        return toResponse(findAuthorizedPayment(paymentId, patientId, isAdmin));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPatientPayments(String patientId) {
        return paymentRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
                .map(PaymentService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    private Payment findAuthorizedPayment(Long paymentId, String patientId, boolean isAdmin) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        if (!isAdmin && !payment.getPatientId().equals(patientId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not authorized to access this payment.");
        }
        return payment;
    }

    private static PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(payment.getPaymentId(), payment.getInvoice().getInvoiceId(),
                payment.getInvoice().getInvoiceNumber(), payment.getGatewayOrderId(),
                payment.getGatewayPaymentId(), payment.getAmount(), payment.getCurrency(),
                payment.getPaymentStatus(), payment.getPaymentMethod(),
                payment.getCreatedAt(), payment.getUpdatedAt());
    }
}
