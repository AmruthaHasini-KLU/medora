package com.healthconnect.patient.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.healthconnect.patient.entity.Patient;
import com.healthconnect.patient.repository.PatientRepository;

@Service
public class PatientService {

    private final PatientRepository repository;

    public PatientService(PatientRepository repository) {
        this.repository = repository;
    }

    public Patient create(Patient p) {
        return repository.save(p);
    }

    public Patient getByEmail(String email) {
        return repository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient profile not found"));
    }

    public Patient updateCurrentProfile(String email, Patient profile) {
        Patient existing = repository.findByEmail(email).orElseGet(Patient::new);
        existing.setEmail(email);
        existing.setName(profile.getName());
        existing.setPhone(profile.getPhone());
        existing.setAge(profile.getAge());
        existing.setGender(profile.getGender());
        return repository.save(existing);
    }

    public List<Patient> getAll() {
        return repository.findAll();
    }

    public Patient getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
    }

    public Patient update(Long id, Patient p) {
        Patient existing = getById(id);
        existing.setName(p.getName());
        existing.setEmail(p.getEmail());
        existing.setPhone(p.getPhone());
        existing.setAge(p.getAge());
        existing.setGender(p.getGender());
        return repository.save(existing);
    }

    public void delete(Long id) {
        repository.deleteById(id);
    }
}