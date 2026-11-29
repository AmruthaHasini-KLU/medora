package com.healthconnect.pharmacy.repository;

import com.healthconnect.pharmacy.entity.Medicine;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Medicine m where m.medicineId = :medicineId")
    Optional<Medicine> findByIdForUpdate(@Param("medicineId") Long medicineId);
}
