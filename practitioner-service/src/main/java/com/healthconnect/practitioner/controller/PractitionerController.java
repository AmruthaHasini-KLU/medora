package com.healthconnect.practitioner.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import com.healthconnect.practitioner.dto.PractitionerDirectoryResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.healthconnect.practitioner.entity.Practitioner;
import com.healthconnect.practitioner.security.JwtAuthenticationFilter;
import com.healthconnect.practitioner.service.PractitionerService;

@RestController
@RequestMapping("/api/practitioners")
public class PractitionerController {

    private final PractitionerService service;

    // Constructor Injection
    public PractitionerController(PractitionerService service) {
        this.service = service;
    }

    @GetMapping("/directory")
    public List<PractitionerDirectoryResponse> getPublicDirectory() {
        return service.getAll().stream().map(PractitionerController::toDirectoryResponse).toList();
    }

    @GetMapping("/directory/{id}")
    public PractitionerDirectoryResponse getPublicDirectoryEntry(@PathVariable Long id) {
        Practitioner practitioner = service.getById(id);
        if (practitioner == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Practitioner not found.");
        }
        return toDirectoryResponse(practitioner);
    }

    // ✅ CREATE Practitioner
    @PostMapping
    public Practitioner create(@RequestBody Practitioner p, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        return service.create(p);
    }

    // ✅ GET ALL Practitioners
    @GetMapping
    public List<Practitioner> getAll(HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "PATIENT", "DOCTOR", "ADMIN");
        return service.getAll();
    }

    // ✅ GET Practitioner BY ID
    @GetMapping("/{id}")
    public Practitioner getById(@PathVariable Long id, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "PATIENT", "DOCTOR", "ADMIN");
        return service.getById(id);
    }

    // ✅ UPDATE Practitioner
    @PutMapping("/{id}")
    public Practitioner update(@PathVariable Long id, @RequestBody Practitioner p, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        return service.update(id, p);
    }

    // ✅ DELETE Practitioner
    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        service.delete(id);
        return "Practitioner deleted successfully";
    }

    private static PractitionerDirectoryResponse toDirectoryResponse(Practitioner practitioner) {
        return new PractitionerDirectoryResponse(
                practitioner.getPractitionerId(),
                practitioner.getName(),
                practitioner.getSpecialization(),
                practitioner.getConsultationFee(),
                practitioner.getAvailabilityStatus());
    }
}