package com.healthconnect.prescription.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.healthconnect.prescription.entity.Prescription;
import com.healthconnect.prescription.security.JwtAuthenticationFilter;
import com.healthconnect.prescription.service.PrescriptionService;

@RestController
@RequestMapping("/api/prescriptions")
public class PrescriptionController {

    private final PrescriptionService service;

    public PrescriptionController(PrescriptionService service) {
        this.service = service;
    }

    @PostMapping
    public Prescription create(@RequestBody Prescription p, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "DOCTOR");
        return service.create(p, request.getHeader("Authorization"));
    }

    @GetMapping("/me")
    public List<Prescription> getMine(HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "PATIENT", "DOCTOR");
        return service.getForUser(role, JwtAuthenticationFilter.requireUser(request));
    }

    @GetMapping
    public List<Prescription> getAll(HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        return service.getAll();
    }

    @GetMapping("/{id}")
    public Prescription getById(@PathVariable Long id, HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "ADMIN", "PATIENT", "DOCTOR");
        String username = JwtAuthenticationFilter.requireUser(request);
        Prescription prescription = service.getById(id);
        if (!"ADMIN".equals(role)
                && !("PATIENT".equals(role) && username.equals(prescription.getPatientId()))
                && !("DOCTOR".equals(role) && username.equals(prescription.getPractitionerEmail()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return prescription;
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        service.delete(id);
    }
}