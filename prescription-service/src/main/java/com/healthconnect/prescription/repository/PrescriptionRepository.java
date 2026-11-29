package com.healthconnect.prescription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.healthconnect.prescription.entity.Prescription;
import java.util.List;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {
    List<Prescription> findByPatientId(String patientId);
    List<Prescription> findByPractitionerEmail(String practitionerEmail);
}