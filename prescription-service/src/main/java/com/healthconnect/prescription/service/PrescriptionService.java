package com.healthconnect.prescription.service;

import java.time.LocalDateTime;
import java.util.List;
import com.healthconnect.prescription.dto.AppointmentDetails;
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
import com.healthconnect.prescription.entity.Prescription;
import com.healthconnect.prescription.repository.PrescriptionRepository;

@Service
public class PrescriptionService {

    private final PrescriptionRepository repository;
    private final RestTemplate restTemplate;

    public PrescriptionService(PrescriptionRepository repository, RestTemplate restTemplate) {
        this.repository = repository;
        this.restTemplate = restTemplate;
    }

    public Prescription create(Prescription p, String authorization) {
        if (p.getAppointmentId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Appointment ID is required");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, authorization);
        AppointmentDetails appointment;
        try {
            ResponseEntity<AppointmentDetails> response = restTemplate.exchange(
                    "http://appointment-service/api/appointments/{id}",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    AppointmentDetails.class,
                    p.getAppointmentId());
            appointment = response.getBody();
        } catch (HttpStatusCodeException exception) {
            throw new ResponseStatusException(exception.getStatusCode(), "Unable to verify appointment access");
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Appointment service is unavailable", exception);
        }
        if (appointment == null || appointment.patientId() == null || appointment.practitionerEmail() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Appointment is missing verified participants");
        }
        p.setPatientId(appointment.patientId());
        p.setPractitionerEmail(appointment.practitionerEmail());
        p.setIssuedDate(LocalDateTime.now());
        return repository.save(p);
    }

    public List<Prescription> getAll() {
        return repository.findAll();
    }

    public Prescription getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Prescription not found"));
    }

    public List<Prescription> getForUser(String role, String username) {
        if ("PATIENT".equals(role)) {
            return repository.findByPatientId(username);
        }
        if ("DOCTOR".equals(role)) {
            return repository.findByPractitionerEmail(username);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public void delete(Long id) {
        repository.deleteById(id);
    }
}