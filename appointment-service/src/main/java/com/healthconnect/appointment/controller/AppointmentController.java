package com.healthconnect.appointment.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.healthconnect.appointment.entity.Appointment;
import com.healthconnect.appointment.security.JwtAuthenticationFilter;
import com.healthconnect.appointment.service.AppointmentService;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @PostMapping
    public Appointment create(@RequestBody Appointment a, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "PATIENT");
        return service.create(
                a,
                JwtAuthenticationFilter.requireUser(request),
                request.getHeader("Authorization"));
    }

    @GetMapping("/me")
    public List<Appointment> getMine(HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "PATIENT", "DOCTOR");
        return service.getForUser(role, JwtAuthenticationFilter.requireUser(request));
    }

    @GetMapping
    public List<Appointment> getAll(HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        return service.getAll();
    }

    @GetMapping("/{id}")
    public Appointment getById(@PathVariable Long id, HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "ADMIN", "PATIENT", "DOCTOR");
        String username = JwtAuthenticationFilter.requireUser(request);
        Appointment appointment = service.getById(id);
        if (!"ADMIN".equals(role)
                && !("PATIENT".equals(role) && username.equals(appointment.getPatientId()))
                && !("DOCTOR".equals(role) && username.equals(appointment.getPractitionerEmail()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return appointment;
    }

    @PutMapping("/{id}")
    public Appointment update(@PathVariable Long id, @RequestBody Appointment a, HttpServletRequest request) {
        String role = JwtAuthenticationFilter.requireRole(request, "ADMIN", "PATIENT", "DOCTOR");
        String username = JwtAuthenticationFilter.requireUser(request);
        Appointment current = service.getById(id);
        if ("ADMIN".equals(role)) {
            return service.updateByAdmin(id, a);
        }
        if ("PATIENT".equals(role) && username.equals(current.getPatientId())) {
            return service.updateByPatient(id, a);
        }
        if ("DOCTOR".equals(role) && username.equals(current.getPractitionerEmail())) {
            return service.updateByPractitioner(id, a.getStatus());
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id, HttpServletRequest request) {
        JwtAuthenticationFilter.requireRole(request, "ADMIN");
        service.delete(id);
    }
}