package com.healthconnect.appointment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.healthconnect.appointment.entity.Appointment;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByPatientId(String patientId);
    List<Appointment> findByPractitionerEmail(String practitionerEmail);
}