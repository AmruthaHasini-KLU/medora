package com.healthconnect.laboratory.repository;

import com.healthconnect.laboratory.entity.LabReport;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabReportRepository extends JpaRepository<LabReport, Long> {
    List<LabReport> findByBooking_PatientUsernameOrderByUploadedAtDesc(String patientUsername);
    Optional<LabReport> findByBooking_BookingId(Long bookingId);
}
