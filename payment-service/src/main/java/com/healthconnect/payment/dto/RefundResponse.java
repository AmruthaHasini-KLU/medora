package com.healthconnect.payment.dto;

import com.healthconnect.payment.entity.RefundStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundResponse(
        Long refundId,
        Long paymentId,
        String gatewayRefundId,
        BigDecimal amount,
        RefundStatus refundStatus,
        String reason,
        LocalDateTime createdAt
) {}
