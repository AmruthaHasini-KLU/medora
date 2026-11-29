package com.healthconnect.pharmacy.repository;

import com.healthconnect.pharmacy.entity.MedicineBatch;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MedicineBatchRepository extends JpaRepository<MedicineBatch, Long> {

    List<MedicineBatch> findByMedicineMedicineIdOrderByExpiryDateAsc(Long medicineId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MedicineBatch b where b.medicine.medicineId = :medicineId "
            + "and b.batchNumber = :batchNumber")
    Optional<MedicineBatch> findByMedicineAndBatchNumberForUpdate(
            @Param("medicineId") Long medicineId, @Param("batchNumber") String batchNumber);

    List<MedicineBatch> findByStockQuantityGreaterThanAndExpiryDateLessThanEqualOrderByExpiryDateAsc(
            int stockQuantity, LocalDate expiryDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MedicineBatch b where b.medicine.medicineId = :medicineId "
            + "and b.expiryDate >= :today and b.stockQuantity > 0 order by b.expiryDate asc")
    List<MedicineBatch> findSellableBatchesForUpdate(
            @Param("medicineId") Long medicineId, @Param("today") LocalDate today);
}
