package com.healthconnect.laboratory.repository;

import com.healthconnect.laboratory.entity.LabTest;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabTestRepository extends JpaRepository<LabTest, Long> {
    List<LabTest> findByAvailableTrue();
    boolean existsByLaboratory_LabIdAndTestCode(Long labId, String testCode);
    boolean existsByLaboratory_LabIdAndTestCodeAndTestIdNot(Long labId, String testCode, Long testId);
}
