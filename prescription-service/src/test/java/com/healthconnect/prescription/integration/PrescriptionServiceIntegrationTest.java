package com.healthconnect.prescription.integration;

import com.healthconnect.prescription.repository.PrescriptionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:prescription-it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "jwt.secret=local-test-signing-secret-that-is-long-enough",
        "eureka.client.enabled=false"
})
class PrescriptionServiceIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private PrescriptionRepository repository;

    @Test
    void patientCanOnlyReadOwnPrescription_andAdminCanDelete() throws Exception {
        com.healthconnect.prescription.entity.Prescription prescription =
                new com.healthconnect.prescription.entity.Prescription();
        prescription.setAppointmentId(7L);
        prescription.setPatientId("patient@example.test");
        prescription.setPractitionerEmail("doctor@example.test");
        prescription.setMedicationDetails("Medicine");
        prescription.setInstructions("Once daily");
        Long id = repository.save(prescription).getPrescriptionId();

        mvc.perform(get("/api/prescriptions/" + id)
                        .requestAttr("authenticatedUser", "other@example.test")
                        .requestAttr("authenticatedRole", "PATIENT"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/prescriptions/me")
                        .requestAttr("authenticatedUser", "patient@example.test")
                        .requestAttr("authenticatedRole", "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].medicationDetails").value("Medicine"));
        mvc.perform(delete("/api/prescriptions/" + id)
                        .requestAttr("authenticatedUser", "admin@example.test")
                        .requestAttr("authenticatedRole", "ADMIN"))
                .andExpect(status().isOk());
        assertFalse(repository.existsById(id));
    }
}
