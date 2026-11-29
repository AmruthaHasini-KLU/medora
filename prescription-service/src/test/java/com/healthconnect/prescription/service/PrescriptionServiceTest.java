package com.healthconnect.prescription.service;

import com.healthconnect.prescription.entity.Prescription;
import com.healthconnect.prescription.repository.PrescriptionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PrescriptionServiceTest {

    private PrescriptionRepository repository;
    private RestTemplate restTemplate;
    private MockRestServiceServer appointmentServer;
    private PrescriptionService service;

    @BeforeEach
    void setUp() {
        repository = mock(PrescriptionRepository.class);
        restTemplate = new RestTemplate();
        appointmentServer = MockRestServiceServer.bindTo(restTemplate).build();
        service = new PrescriptionService(repository, restTemplate);
    }

    @Test
    void createUsesAppointmentServiceToResolveAndVerifyPatientAndDoctor() {
        Prescription prescription = new Prescription();
        prescription.setAppointmentId(7L);
        prescription.setPatientId("untrusted@example.test");
        appointmentServer.expect(requestTo("http://appointment-service/api/appointments/7"))
                .andRespond(withSuccess(
                        "{\"patientId\":\"patient@example.test\",\"practitionerEmail\":\"doctor@example.test\"}",
                        MediaType.APPLICATION_JSON));
        when(repository.save(prescription)).thenReturn(prescription);

        assertSame(prescription, service.create(prescription, "Bearer doctor-token"));

        assertEquals("patient@example.test", prescription.getPatientId());
        assertEquals("doctor@example.test", prescription.getPractitionerEmail());
        assertNotNull(prescription.getIssuedDate());
        appointmentServer.verify();
        verify(repository).save(prescription);
    }

    @Test
    void patientAndDoctorQueriesAreScopedByAuthenticatedIdentity() {
        List<Prescription> prescriptions = List.of(new Prescription());
        when(repository.findByPatientId("patient@example.test")).thenReturn(prescriptions);
        when(repository.findByPractitionerEmail("doctor@example.test")).thenReturn(prescriptions);

        assertSame(prescriptions, service.getForUser("PATIENT", "patient@example.test"));
        assertSame(prescriptions, service.getForUser("DOCTOR", "doctor@example.test"));
        verify(repository).findByPatientId("patient@example.test");
        verify(repository).findByPractitionerEmail("doctor@example.test");
    }

    @Test
    void getAllAndDeleteDelegateToRepository() {
        List<Prescription> prescriptions = List.of(new Prescription());
        when(repository.findAll()).thenReturn(prescriptions);
        assertSame(prescriptions, service.getAll());

        service.delete(1L);
        verify(repository).deleteById(1L);
    }

    @Test
    void missingPrescriptionReturnsNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        assertEquals(404, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.getById(1L)).getStatusCode().value());
    }
}
