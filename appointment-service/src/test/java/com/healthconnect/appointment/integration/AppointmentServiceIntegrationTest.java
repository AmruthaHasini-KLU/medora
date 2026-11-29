package com.healthconnect.appointment.integration;

import com.healthconnect.appointment.repository.AppointmentRepository;
import com.healthconnect.appointment.entity.Appointment;
import java.time.LocalDateTime;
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
        "spring.datasource.url=jdbc:h2:mem:appointment-it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "jwt.secret=local-test-signing-secret-that-is-long-enough",
        "eureka.client.enabled=false"
})
class AppointmentServiceIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private AppointmentRepository repository;

    @Test
    void ownershipAndStatusWorkflow_isEnforcedForPatientAndDoctor() throws Exception {
        Appointment appointment = new Appointment();
        appointment.setPatientId("patient@example.test");
        appointment.setPractitionerId("7");
        appointment.setPractitionerEmail("doctor@example.test");
        appointment.setAppointmentTime(LocalDateTime.now().plusDays(1));
        appointment.setStatus("REQUESTED");
        appointment.setReason("Consultation");
        Long id = repository.save(appointment).getAppointmentId();

        mvc.perform(get("/api/appointments/me")
                        .requestAttr("authenticatedUser", "patient@example.test")
                        .requestAttr("authenticatedRole", "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].appointmentId").value(id));
        mvc.perform(get("/api/appointments/" + id)
                        .requestAttr("authenticatedUser", "other@example.test")
                        .requestAttr("authenticatedRole", "PATIENT"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/appointments/" + id).contentType(MediaType.APPLICATION_JSON)
                        .requestAttr("authenticatedUser", "doctor@example.test")
                        .requestAttr("authenticatedRole", "DOCTOR")
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(delete("/api/appointments/" + id)
                        .requestAttr("authenticatedUser", "admin@example.test")
                        .requestAttr("authenticatedRole", "ADMIN"))
                .andExpect(status().isOk());
        assertFalse(repository.existsById(id));
    }
}
