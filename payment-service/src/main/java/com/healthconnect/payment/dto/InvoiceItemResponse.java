package com.healthconnect.payment.dto;

import com.healthconnect.payment.entity.ItemType;
import java.math.BigDecimal;

public record InvoiceItemResponse(
        Long itemId,
        ItemType itemType,
        Long referenceId,
        String description,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice
) {}
