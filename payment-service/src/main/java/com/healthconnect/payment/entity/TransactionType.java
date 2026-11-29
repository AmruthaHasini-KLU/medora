package com.healthconnect.payment.entity;

public enum TransactionType {
    ORDER_CREATED,
    PAYMENT_VERIFIED,
    PAYMENT_AUTHORIZED,
    PAYMENT_CAPTURED,
    PAYMENT_FAILED,
    WEBHOOK_RECEIVED,
    REFUND_CREATED,
    REFUND_PROCESSED,
    REFUND_FAILED
}
