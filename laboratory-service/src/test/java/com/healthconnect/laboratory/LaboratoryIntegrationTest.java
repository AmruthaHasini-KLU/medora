package com.healthconnect.laboratory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthconnect.laboratory.dto.AppointmentDetails;
import com.healthconnect.laboratory.entity.LabBooking;
import com.healthconnect.laboratory.entity.LabTest;
import com.healthconnect.laboratory.entity.Laboratory;
import com.healthconnect.laboratory.repository.LabBookingRepository;
import com.healthconnect.laboratory.repository.LabReportRepository;
import com.healthconnect.laboratory.repository.LabTestRepository;
import com.healthconnect.laboratory.repository.LaboratoryRepository;
import com.healthconnect.laboratory.service.AppointmentClient;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:laboratory-it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "jwt.secret=local-test-signing-secret-that-is-long-enough",
        "eureka.client.enabled=false",
        "laboratory.appointment-service-url=http://localhost:8084"
})
class LaboratoryIntegrationTest {

    private static final String TEST_SECRET = "local-test-signing-secret-that-is-long-enough";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private LaboratoryRepository laboratoryRepository;
    @Autowired private LabTestRepository labTestRepository;
    @Autowired private LabBookingRepository labBookingRepository;
    @Autowired private LabReportRepository labReportRepository;
    @MockBean private AppointmentClient appointmentClient;

    private LabTest availableTest;

    @BeforeEach
    void setUp() {
        labReportRepository.deleteAll();
        labBookingRepository.deleteAll();
        labTestRepository.deleteAll();
        laboratoryRepository.deleteAll();

        Laboratory lab = new Laboratory();
        lab.setLabName("Medora Central Lab");
        lab.setAddress("1 Health Street");
        lab.setActive(true);
        lab.setCreatedAt(LocalDateTime.now());
        lab.setUpdatedAt(LocalDateTime.now());
        lab = laboratoryRepository.save(lab);

        availableTest = new LabTest();
        availableTest.setLaboratory(lab);
        availableTest.setTestCode("CBC");
        availableTest.setTestName("Complete Blood Count");
        availableTest.setPrice(new BigDecimal("35.00"));
        availableTest.setSampleType("Blood");
        availableTest.setHomeCollectionAvailable(true);
        availableTest.setTurnaroundHours(24);
        availableTest.setAvailable(true);
        availableTest.setUpdatedAt(LocalDateTime.now());
        availableTest.setUpdatedBy("labstaff@medora.test");
        availableTest = labTestRepository.save(availableTest);
    }

    @Test
    void laboratoryApisRequireJwtAndEnforceAdministrativeRoles() throws Exception {
        mvc.perform(get("/api/laboratory/tests"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/laboratory/tests")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/laboratory/labs")
                        .header("Authorization", bearer("LAB_STAFF", "staff@medora.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(labJson()))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/laboratory/labs")
                        .header("Authorization", bearer("ADMIN", "admin@medora.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(labJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.labName").value("Medora North Lab"));

        Long labId = laboratoryRepository.findAll().stream()
                .filter(lab -> "Medora North Lab".equals(lab.getLabName()))
                .findFirst().orElseThrow().getLabId();
        String testJson = """
                {
                  "labId": %d,
                  "testCode": "LIPID",
                  "testName": "Lipid Profile",
                  "price": 25.50,
                  "sampleType": "Blood",
                  "homeCollectionAvailable": false,
                  "turnaroundHours": 24,
                  "available": true
                }
                """.formatted(labId);
        mvc.perform(post("/api/laboratory/tests")
                        .header("Authorization", bearer("LAB_STAFF", "staff@medora.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(testJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.testName").value("Lipid Profile"));
        mvc.perform(post("/api/laboratory/tests")
                        .header("Authorization", bearer("PATIENT", "patient@medora.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(testJson))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/laboratory/tests/" + availableTest.getTestId() + "/price")
                        .header("Authorization", bearer("PATIENT", "patient@medora.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(35.0));
    }

    @Test
    void bookingUsesServerPriceAndRequiresHomeCollectionDetails() throws Exception {
        String base = "{\"testId\":" + availableTest.getTestId() + ",\"homeCollection\":true}";
        mvc.perform(post("/api/laboratory/bookings")
                        .header("Authorization", bearer("PATIENT", "patient@medora.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(base))
                .andExpect(status().isBadRequest());

        String request = """
                {
                  "testId": %d,
                  "homeCollection": true,
                  "price": 0.01,
                  "collectionAddress": "12 Example Road",
                  "preferredCollectionAt": "2099-01-01T10:00:00"
                }
                """.formatted(availableTest.getTestId());
        mvc.perform(post("/api/laboratory/bookings")
                        .header("Authorization", bearer("PATIENT", "patient@medora.test"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(35.0))
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.trackingCode").isNotEmpty());
    }

    @Test
    void patientsCanAccessOnlyTheirOwnBookingAndBookingVerification() throws Exception {
        long bookingId = createBooking("patient@medora.test", null);

        mvc.perform(get("/api/laboratory/bookings/{id}", bookingId)
                        .header("Authorization", bearer("PATIENT", "patient@medora.test")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/laboratory/bookings/{id}/verification", bookingId)
                        .header("Authorization", bearer("PATIENT", "patient@medora.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(35.0))
                .andExpect(jsonPath("$.payable").value(true));
        mvc.perform(get("/api/laboratory/bookings/{id}", bookingId)
                        .header("Authorization", bearer("PATIENT", "other@medora.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void labStaffCanProgressSamplesUploadReportsAndPatientsOwnTheirHistory() throws Exception {
        long bookingId = createBooking("patient@medora.test", null);
        String labStaff = bearer("LAB_STAFF", "staff@medora.test");

        mvc.perform(put("/api/laboratory/bookings/{id}/status", bookingId)
                        .header("Authorization", labStaff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SAMPLE_COLLECTED\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/laboratory/bookings/{id}/status", bookingId)
                        .header("Authorization", labStaff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROCESS\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/laboratory/bookings/{id}/status", bookingId)
                        .header("Authorization", labStaff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BOOKED\"}"))
                .andExpect(status().isConflict());

        MockMultipartFile file = new MockMultipartFile(
                "file", "result.pdf", "application/pdf", "sample report".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile summary = new MockMultipartFile(
                "summary", "", "text/plain", "Normal CBC".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/laboratory/bookings/{id}/reports", bookingId)
                        .file(file)
                        .file(summary)
                        .header("Authorization", labStaff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultSummary").value("Normal CBC"));

        Long reportId = labReportRepository.findByBooking_BookingId(bookingId).orElseThrow().getReportId();
        mvc.perform(get("/api/laboratory/patients/me/reports")
                        .header("Authorization", bearer("PATIENT", "patient@medora.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportId").value(reportId));
        mvc.perform(get("/api/laboratory/reports/{id}", reportId)
                        .header("Authorization", bearer("PATIENT", "other@medora.test")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/laboratory/reports/{id}", reportId)
                        .header("Authorization", bearer("PATIENT", "patient@medora.test")))
                .andExpect(status().isOk());
    }

    @Test
    void doctorCanReadReportsOnlyForTheirAppointmentPatient() throws Exception {
        when(appointmentClient.getAppointment(eq(55L), anyString()))
                .thenReturn(new AppointmentDetails(55L, "patient@medora.test", "doctor@medora.test"));
        long bookingId = createBooking("patient@medora.test", 55L);
        progressToInProcess(bookingId);
        uploadReport(bookingId);
        long reportId = labReportRepository.findByBooking_BookingId(bookingId).orElseThrow().getReportId();

        mvc.perform(get("/api/laboratory/reports/{id}", reportId)
                        .header("Authorization", bearer("DOCTOR", "doctor@medora.test")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/laboratory/patients/{patient}/reports", "patient@medora.test")
                        .header("Authorization", bearer("DOCTOR", "doctor@medora.test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportId").value(reportId));
        mvc.perform(get("/api/laboratory/reports/{id}", reportId)
                        .header("Authorization", bearer("DOCTOR", "another-doctor@medora.test")))
                .andExpect(status().isForbidden());
    }

    private long createBooking(String patientUsername, Long appointmentId) throws Exception {
        String appointmentJson = appointmentId == null ? "" : ",\"appointmentId\":" + appointmentId;
        String request = "{\"testId\":" + availableTest.getTestId()
                + ",\"homeCollection\":false" + appointmentJson + "}";
        MvcResult result = mvc.perform(post("/api/laboratory/bookings")
                        .header("Authorization", bearer("PATIENT", patientUsername))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("bookingId").asLong();
    }

    private void progressToInProcess(long bookingId) throws Exception {
        String staff = bearer("LAB_STAFF", "staff@medora.test");
        mvc.perform(put("/api/laboratory/bookings/{id}/status", bookingId)
                        .header("Authorization", staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SAMPLE_COLLECTED\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/laboratory/bookings/{id}/status", bookingId)
                        .header("Authorization", staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROCESS\"}"))
                .andExpect(status().isOk());
    }

    private void uploadReport(long bookingId) throws Exception {
        mvc.perform(multipart("/api/laboratory/bookings/{id}/reports", bookingId)
                        .file(new MockMultipartFile("file", "result.pdf", "application/pdf",
                                "sample report".getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", bearer("LAB_STAFF", "staff@medora.test")))
                .andExpect(status().isOk());
    }

    private String bearer(String role, String username) {
        var key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject(username)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key)
                .compact();
        return "Bearer " + token;
    }

    private String labJson() {
        return """
                {
                  "labName":"Medora North Lab",
                  "address":"22 Test Avenue",
                  "phone":"+1-555-0100",
                  "email":"north@medora.test",
                  "active":true
                }
                """;
    }
}
