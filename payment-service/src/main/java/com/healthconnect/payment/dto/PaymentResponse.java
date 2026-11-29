package com.healthconnect.payment.dto;

import com.healthconnect.payment.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long paymentId,
        Long invoiceId,
        String invoiceNumber,
        String gatewayOrderId,
        String gatewayPaymentId,
        BigDecimal amount,
        String currency,
        PaymentStatus paymentStatus,
        String paymentMethod,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
