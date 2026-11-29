package com.healthconnect.payment.dto;

import com.healthconnect.payment.entity.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record InvoiceResponse(
        Long invoiceId,
        String invoiceNumber,
        String patientId,
        BigDecimal subtotal,
        BigDecimal tax,
        BigDecimal totalAmount,
        String currency,
        InvoiceStatus invoiceStatus,
        LocalDateTime invoiceDate,
        List<InvoiceItemResponse> items
) {}
