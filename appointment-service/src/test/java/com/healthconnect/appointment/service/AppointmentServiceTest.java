package com.healthconnect.appointment.service;

import com.healthconnect.appointment.entity.Appointment;
import com.healthconnect.appointment.repository.AppointmentRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AppointmentServiceTest {

    private AppointmentRepository repository;
    private RestTemplate restTemplate;
    private MockRestServiceServer practitionerServer;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        repository = mock(AppointmentRepository.class);
        restTemplate = new RestTemplate();
        practitionerServer = MockRestServiceServer.bindTo(restTemplate).build();
        service = new AppointmentService(repository, restTemplate);
    }

    @Test
    void createVerifiesPractitionerAndUsesAuthenticatedPatientIdentity() {
        Appointment appointment = new Appointment();
        appointment.setPractitionerId("7");
        appointment.setPatientId("attacker@example.test");
        appointment.setAppointmentTime(LocalDateTime.now().plusDays(1));
        practitionerServer.expect(requestTo("http://PRACTITIONER-SERVICE/api/practitioners/7"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"name\":\"Dr Rao\",\"email\":\"doctor@example.test\"}",
                        MediaType.APPLICATION_JSON));
        when(repository.save(appointment)).thenReturn(appointment);

        Appointment result = service.create(appointment, "patient@example.test", "Bearer verified-token");

        assertSame(appointment, result);
        assertEquals("patient@example.test", appointment.getPatientId());
        assertEquals("doctor@example.test", appointment.getPractitionerEmail());
        assertEquals("REQUESTED", appointment.getStatus());
        assertNotNull(appointment.getCreatedAt());
        practitionerServer.verify();
        verify(repository).save(appointment);
    }

    @Test
    void getForUserOnlyQueriesAppointmentsBelongingToThatPrincipal() {
        List<Appointment> appointments = List.of(new Appointment());
        when(repository.findByPatientId("patient@example.test")).thenReturn(appointments);
        when(repository.findByPractitionerEmail("doctor@example.test")).thenReturn(appointments);

        assertSame(appointments, service.getForUser("PATIENT", "patient@example.test"));
        assertSame(appointments, service.getForUser("DOCTOR", "doctor@example.test"));
        verify(repository).findByPatientId("patient@example.test");
        verify(repository).findByPractitionerEmail("doctor@example.test");
    }

    @Test
    void practitionerStatusTransitionsRejectUnapprovedChanges() {
        Appointment appointment = new Appointment();
        appointment.setStatus("REQUESTED");
        when(repository.findById(1L)).thenReturn(Optional.of(appointment));
        when(repository.save(appointment)).thenReturn(appointment);

        service.updateByPractitioner(1L, "CONFIRMED");

        assertEquals("CONFIRMED", appointment.getStatus());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateByPractitioner(1L, "REQUESTED"));
    }

    @Test
    void getByIdWhenMissingReturnsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        assertEquals(404, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.getById(1L)).getStatusCode().value());
    }

    @Test
    void getAllAndDeleteDelegateToRepository() {
        List<Appointment> appointments = List.of(new Appointment());
        when(repository.findAll()).thenReturn(appointments);
        assertSame(appointments, service.getAll());

        service.delete(1L);
        verify(repository).deleteById(1L);
    }
}
