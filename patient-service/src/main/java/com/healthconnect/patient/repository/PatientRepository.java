package com.healthconnect.patient.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.healthconnect.patient.entity.Patient;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    Optional<Patient> findByEmail(String email);
}