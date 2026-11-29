package com.healthconnect.pharmacy;

import com.healthconnect.pharmacy.dto.BatchRequest;
import com.healthconnect.pharmacy.dto.MedicineRequest;
import com.healthconnect.pharmacy.dto.PrescriptionDetails;
import com.healthconnect.pharmacy.dto.StockAdjustmentRequest;
import com.healthconnect.pharmacy.entity.Medicine;
import com.healthconnect.pharmacy.repository.DispensationRepository;
import com.healthconnect.pharmacy.repository.MedicineAuditRepository;
import com.healthconnect.pharmacy.repository.MedicineBatchRepository;
import com.healthconnect.pharmacy.repository.MedicineRepository;
import com.healthconnect.pharmacy.service.MedicineService;
import com.healthconnect.pharmacy.service.PrescriptionVerifier;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:pharmacy-it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "jwt.secret=local-test-signing-secret-that-is-long-enough",
        "eureka.client.enabled=false",
        "pharmacy.prescription-service-url=http://localhost:8085"
})
class PharmacyIntegrationTest {

    private static final String TEST_SECRET = "local-test-signing-secret-that-is-long-enough";

    @Autowired private MockMvc mvc;
    @Autowired private MedicineService medicineService;
    @Autowired private MedicineRepository medicineRepository;
    @Autowired private MedicineBatchRepository batchRepository;
    @Autowired private MedicineAuditRepository auditRepository;
    @Autowired private DispensationRepository dispensationRepository;
    @MockBean private PrescriptionVerifier prescriptionVerifier;

    @BeforeEach
    void clearData() {
        batchRepository.deleteAll();
        auditRepository.deleteAll();
        dispensationRepository.deleteAll();
        medicineRepository.deleteAll();
    }

    @Test
    void apiRequiresValidJwtAndPharmacyRoleForWrites() throws Exception {
        mvc.perform(get("/api/pharmacy/medicines"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pharmacy/medicines")
                        .header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/pharmacy/medicines")
                        .header("Authorization", bearer("PATIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(medicineJson()))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/pharmacy/medicines")
                        .header("Authorization", bearer("PHARMACIST"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(medicineJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.medicineName").value("Aspirin"))
                .andExpect(jsonPath("$.availabilityStatus").value("OUT_OF_STOCK"));
        mvc.perform(get("/api/pharmacy/medicines")
                        .header("Authorization", bearer("PATIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].medicineName").value("Aspirin"));
    }

    @Test
    void inventoryAlertsIncludeLowStockAndNearExpiryBatches() throws Exception {
        Medicine medicine = medicineService.createMedicine(medicineRequest("Aspirin", false, 5), "pharmacist");
        medicineService.addBatch(medicine.getMedicineId(),
                new BatchRequest("LOT-LOW", LocalDate.now().plusDays(10), 2), "pharmacist");

        mvc.perform(get("/api/pharmacy/alerts").header("Authorization", bearer("PHARMACIST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStock[0].medicineName").value("Aspirin"))
                .andExpect(jsonPath("$.expiring[0].batchNumber").value("LOT-LOW"));

        Medicine expired = medicineService.createMedicine(medicineRequest("Old stock", false, 0), "pharmacist");
        medicineService.addBatch(expired.getMedicineId(),
                new BatchRequest("LOT-EXPIRED", LocalDate.now().minusDays(1), 4), "pharmacist");
        Medicine updated = medicineRepository.findById(expired.getMedicineId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(0, updated.getAvailableStock());
        org.junit.jupiter.api.Assertions.assertEquals("EXPIRED", updated.getAvailabilityStatus());
    }

    @Test
    void dispensingRequiresMatchingPrescriptionAndConsumesEarliestValidBatch() {
        Medicine medicine = medicineService.createMedicine(medicineRequest("Aspirin", true, 1), "pharmacist");
        medicineService.addBatch(medicine.getMedicineId(),
                new BatchRequest("LOT-LATER", LocalDate.now().plusDays(90), 3), "pharmacist");
        medicineService.addBatch(medicine.getMedicineId(),
                new BatchRequest("LOT-SOONER", LocalDate.now().plusDays(30), 2), "pharmacist");
        when(prescriptionVerifier.getPrescription(42L))
                .thenReturn(new PrescriptionDetails(42L, "Aspirin 100 mg once daily"));
        when(prescriptionVerifier.getPrescription(43L))
                .thenReturn(new PrescriptionDetails(43L, "Paracetamol 500 mg"));

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> medicineService.dispense(
                        new com.healthconnect.pharmacy.dto.DispenseRequest(medicine.getMedicineId(), null, 1),
                        "pharmacist"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> medicineService.dispense(
                        new com.healthconnect.pharmacy.dto.DispenseRequest(medicine.getMedicineId(), 43L, 1),
                        "pharmacist"));

        medicineService.dispense(
                new com.healthconnect.pharmacy.dto.DispenseRequest(medicine.getMedicineId(), 42L, 3),
                "pharmacist");

        var batches = batchRepository.findByMedicineMedicineIdOrderByExpiryDateAsc(medicine.getMedicineId());
        org.junit.jupiter.api.Assertions.assertEquals(0, batches.get(0).getStockQuantity());
        org.junit.jupiter.api.Assertions.assertEquals(2, batches.get(1).getStockQuantity());
        org.junit.jupiter.api.Assertions.assertEquals(2,
                medicineRepository.findById(medicine.getMedicineId()).orElseThrow().getAvailableStock());
        org.junit.jupiter.api.Assertions.assertTrue(auditRepository
                .findByMedicineIdOrderByChangedAtDesc(medicine.getMedicineId()).stream()
                .anyMatch(entry -> entry.getChangedField().startsWith("batchStock:")));
        org.junit.jupiter.api.Assertions.assertEquals(1, dispensationRepository.count());
    }

    @Test
    void expiredStockCannotBeDispensed() {
        Medicine medicine = medicineService.createMedicine(medicineRequest("Vitamin C", false, 0), "pharmacist");
        medicineService.addBatch(medicine.getMedicineId(),
                new BatchRequest("LOT-OLD", LocalDate.now().minusDays(1), 8), "pharmacist");

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> medicineService.dispense(
                        new com.healthconnect.pharmacy.dto.DispenseRequest(medicine.getMedicineId(), null, 1),
                        "pharmacist"));
    }

    @Test
    void medicineAvailabilityReflectsBatchExpiryWithoutAWrite() {
        Medicine medicine = medicineService.createMedicine(medicineRequest("Vitamin D", false, 0), "pharmacist");
        medicineService.addBatch(medicine.getMedicineId(),
                new BatchRequest("LOT-EXPIRING", LocalDate.now().plusDays(2), 4), "pharmacist");
        var batch = batchRepository.findByMedicineMedicineIdOrderByExpiryDateAsc(medicine.getMedicineId()).get(0);
        batch.setExpiryDate(LocalDate.now().minusDays(1));
        batchRepository.save(batch);

        Medicine current = medicineService.getMedicine(medicine.getMedicineId());

        org.junit.jupiter.api.Assertions.assertEquals(0, current.getAvailableStock());
        org.junit.jupiter.api.Assertions.assertEquals("EXPIRED", current.getAvailabilityStatus());
        org.junit.jupiter.api.Assertions.assertEquals(4,
                medicineRepository.findById(medicine.getMedicineId()).orElseThrow().getAvailableStock());
    }

    @Test
    void stockAdjustmentsAreAuditedAndCannotMakeInventoryNegative() {
        Medicine medicine = medicineService.createMedicine(medicineRequest("Ibuprofen", false, 1), "pharmacist");
        medicineService.addBatch(medicine.getMedicineId(),
                new BatchRequest("LOT-ADJUST", LocalDate.now().plusDays(100), 5), "pharmacist");

        medicineService.adjustBatchStock(medicine.getMedicineId(), "LOT-ADJUST",
                new StockAdjustmentRequest(-2, "Damaged stock"), "pharmacist");

        org.junit.jupiter.api.Assertions.assertEquals(3,
                medicineRepository.findById(medicine.getMedicineId()).orElseThrow().getAvailableStock());
        org.junit.jupiter.api.Assertions.assertTrue(auditRepository
                .findByMedicineIdOrderByChangedAtDesc(medicine.getMedicineId()).stream()
                .anyMatch(entry -> "stockAdjustmentReason:LOT-ADJUST".equals(entry.getChangedField())));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> medicineService.adjustBatchStock(medicine.getMedicineId(), "LOT-ADJUST",
                        new StockAdjustmentRequest(-4, "Invalid adjustment"), "pharmacist"));
    }

    @Test
    void priceChangesAreRecordedWithTheActor() {
        Medicine medicine = medicineService.createMedicine(medicineRequest("Ibuprofen", false, 1), "pharmacist");
        MedicineRequest updatedRequest = new MedicineRequest(
                "Ibuprofen", "Ibuprofen", null, "General", null, "100 mg", "Tablet",
                "Medora Labs", new BigDecimal("15.00"), 1, false);

        medicineService.updateMedicine(medicine.getMedicineId(), updatedRequest, "pharmacist-two");

        org.junit.jupiter.api.Assertions.assertTrue(auditRepository
                .findByMedicineIdOrderByChangedAtDesc(medicine.getMedicineId()).stream()
                .anyMatch(entry -> "unitPrice".equals(entry.getChangedField())
                        && "12.50".equals(entry.getOldValue())
                        && "15.00".equals(entry.getNewValue())
                        && "pharmacist-two".equals(entry.getChangedBy())));
    }

    private String bearer(String role) {
        var key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject("pharmacist@medora.test")
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key)
                .compact();
        return "Bearer " + token;
    }

    private MedicineRequest medicineRequest(String name, boolean requiresPrescription, int minimumStock) {
        return new MedicineRequest(name, name, null, "General", null, "100 mg", "Tablet",
                "Medora Labs", new BigDecimal("12.50"), minimumStock, requiresPrescription);
    }

    private String medicineJson() {
        return """
                {
                  "medicineName":"Aspirin",
                  "genericName":"Aspirin",
                  "category":"General",
                  "unitPrice":12.50,
                  "minimumStock":2,
                  "requiresPrescription":false
                }
                """;
    }
}
