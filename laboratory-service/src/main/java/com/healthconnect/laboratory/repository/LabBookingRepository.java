package com.healthconnect.laboratory.repository;

import com.healthconnect.laboratory.entity.LabBooking;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabBookingRepository extends JpaRepository<LabBooking, Long> {
    List<LabBooking> findByPatientUsernameOrderByBookedAtDesc(String patientUsername);
    List<LabBooking> findAllByOrderByBookedAtDesc();
}
