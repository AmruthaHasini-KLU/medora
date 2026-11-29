package com.healthconnect.payment.dto;

import java.math.BigDecimal;

public record PaymentOrderResponse(
        Long paymentId,
        Long invoiceId,
        String gatewayOrderId,
        long amountMinor,
        BigDecimal amount,
        String currency,
        String keyId,
        String paymentStatus
) {}
