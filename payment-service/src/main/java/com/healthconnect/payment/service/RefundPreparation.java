package com.healthconnect.payment.service;

import com.healthconnect.payment.entity.Refund;

public record RefundPreparation(Refund refund, boolean alreadySubmitted) {}
