package com.healthconnect.payment.repository;

import com.healthconnect.payment.entity.Refund;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByPayment_PaymentId(Long paymentId);
    Optional<Refund> findByPayment_PaymentIdAndIdempotencyKey(Long paymentId, String idempotencyKey);
    Optional<Refund> findByGatewayRefundId(String gatewayRefundId);
}
