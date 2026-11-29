package com.healthconnect.payment.controller;

import com.healthconnect.payment.service.RazorpayGatewayUnavailableException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class PaymentExceptionHandler {

    @ExceptionHandler(RazorpayGatewayUnavailableException.class)
    public ResponseEntity<Map<String, String>> razorpayNotConfigured(
            RazorpayGatewayUnavailableException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("error", exception.getMessage()));
    }
}
