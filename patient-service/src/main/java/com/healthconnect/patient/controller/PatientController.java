package com.healthconnect.patient.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.healthconnect.patient.entity.Patient;
import com.healthconnect.patient.security.JwtAuthenticationFilter;
import com.healthconnect.patient.service.PatientService;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    @PostMapping
    public Patient create(@RequestBody Patient p, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        return service.create(p);
    }

    @GetMapping("/me")
    public Patient getCurrentProfile(HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "PATIENT");
        return service.getByEmail(JwtAuthenticationFilter.requireUser(request));
    }

    @PutMapping("/me")
    public Patient updateCurrentProfile(@RequestBody Patient p, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "PATIENT");
        return service.updateCurrentProfile(JwtAuthenticationFilter.requireUser(request), p);
    }

    @GetMapping
    public List<Patient> getAll(HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        return service.getAll();
    }

    @GetMapping("/{id}")
    public Patient getById(@PathVariable Long id, HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "ADMIN", "PATIENT");
        Patient patient = service.getById(id);
        if (!"ADMIN".equals(role) && !JwtAuthenticationFilter.requireUser(request).equals(patient.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return patient;
    }

    @PutMapping("/{id}")
    public Patient update(@PathVariable Long id, @RequestBody Patient p, HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "ADMIN", "PATIENT");
        Patient current = service.getById(id);
        if (!"ADMIN".equals(role) && !JwtAuthenticationFilter.requireUser(request).equals(current.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (!"ADMIN".equals(role)) {
            p.setEmail(current.getEmail());
        }
        return service.update(id, p);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        service.delete(id);
    }
}