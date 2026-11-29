package com.healthconnect.payment.repository;

import com.healthconnect.payment.entity.Invoice;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByPatientIdOrderByInvoiceDateDesc(String patientId);
    Optional<Invoice> findByInvoiceIdAndPatientId(Long invoiceId, String patientId);
    Optional<Invoice> findByPatientIdAndIdempotencyKey(String patientId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.invoiceId = :invoiceId and i.patientId = :patientId")
    Optional<Invoice> findByInvoiceIdAndPatientIdForUpdate(
            @Param("invoiceId") Long invoiceId, @Param("patientId") String patientId);
}
