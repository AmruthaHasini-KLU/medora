package com.healthconnect.payment.repository;

import com.healthconnect.payment.entity.Payment;
import com.healthconnect.payment.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByPatientIdOrderByCreatedAtDesc(String patientId);
    Optional<Payment> findByPaymentIdAndPatientId(Long paymentId, String patientId);
    Optional<Payment> findFirstByInvoice_InvoiceIdAndPaymentStatusOrderByCreatedAtDesc(
            Long invoiceId, PaymentStatus paymentStatus);
    Optional<Payment> findByPatientIdAndIdempotencyKey(String patientId, String idempotencyKey);
    Optional<Payment> findByGatewayOrderId(String gatewayOrderId);
    Optional<Payment> findByGatewayPaymentId(String gatewayPaymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.paymentId = :paymentId")
    Optional<Payment> findByIdForUpdate(@Param("paymentId") Long paymentId);
}
