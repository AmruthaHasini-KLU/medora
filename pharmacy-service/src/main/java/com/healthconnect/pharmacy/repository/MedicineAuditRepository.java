package com.healthconnect.pharmacy.repository;

import com.healthconnect.pharmacy.entity.MedicineAudit;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicineAuditRepository extends JpaRepository<MedicineAudit, Long> {

    List<MedicineAudit> findByMedicineIdOrderByChangedAtDesc(Long medicineId);
}
