package com.healthconnect.payment.repository;

import com.healthconnect.payment.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    boolean existsByGatewayEventId(String gatewayEventId);
}
