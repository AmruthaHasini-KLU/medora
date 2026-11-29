package com.healthconnect.appointment.service;

import java.time.LocalDateTime;
import java.util.List;
import com.healthconnect.appointment.dto.PractitionerDetails;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import com.healthconnect.appointment.entity.Appointment;
import com.healthconnect.appointment.repository.AppointmentRepository;

@Service
public class AppointmentService {

    private final AppointmentRepository repository;
    private final RestTemplate restTemplate;

    public AppointmentService(AppointmentRepository repository, RestTemplate restTemplate) {
        this.repository = repository;
        this.restTemplate = restTemplate;
    }

    public Appointment create(Appointment a, String patientId, String authorization) {
        if (a.getAppointmentTime() == null || a.getPractitionerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Appointment time and practitioner are required");
        }
        Long practitionerId;
        try {
            practitionerId = Long.valueOf(a.getPractitionerId());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid practitioner ID");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, authorization);
        PractitionerDetails practitioner;
        try {
            ResponseEntity<PractitionerDetails> response = restTemplate.exchange(
                    "http://PRACTITIONER-SERVICE/api/practitioners/{id}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    PractitionerDetails.class,
                    practitionerId);
            practitioner = response.getBody();
        } catch (HttpStatusCodeException exception) {
            throw new ResponseStatusException(exception.getStatusCode(), "Unable to verify practitioner");
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Practitioner service is unavailable", exception);
        }
        if (practitioner == null || practitioner.email() == null || practitioner.email().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Practitioner is not linked to an account");
        }

        a.setPatientId(patientId);
        a.setPractitionerEmail(practitioner.email());
        a.setStatus("REQUESTED");
        a.setCreatedAt(LocalDateTime.now());
        return repository.save(a);
    }

    public List<Appointment> getAll() {
        return repository.findAll();
    }

    public List<Appointment> getForUser(String role, String username) {
        if ("PATIENT".equals(role)) {
            return repository.findByPatientId(username);
        }
        if ("DOCTOR".equals(role)) {
            return repository.findByPractitionerEmail(username);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public Appointment getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
    }

    public Appointment updateByAdmin(Long id, Appointment updated) {
        Appointment a = getById(id);
        a.setAppointmentTime(updated.getAppointmentTime());
        a.setReason(updated.getReason());
        a.setStatus(updated.getStatus());
        return repository.save(a);
    }

    public Appointment updateByPatient(Long id, Appointment updated) {
        Appointment appointment = getById(id);
        if (!"REQUESTED".equals(appointment.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only requested appointments can be edited");
        }
        appointment.setAppointmentTime(updated.getAppointmentTime());
        appointment.setReason(updated.getReason());
        return repository.save(appointment);
    }

    public Appointment updateByPractitioner(Long id, String status) {
        Appointment appointment = getById(id);
        boolean validTransition = ("REQUESTED".equals(appointment.getStatus())
                        && ("CONFIRMED".equals(status) || "CANCELLED".equals(status)))
                || ("CONFIRMED".equals(appointment.getStatus())
                        && ("COMPLETED".equals(status) || "CANCELLED".equals(status)));
        if (!validTransition) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid appointment status transition");
        }
        appointment.setStatus(status);
        return repository.save(appointment);
    }

    public void delete(Long id) {
        repository.deleteById(id);
    }
}