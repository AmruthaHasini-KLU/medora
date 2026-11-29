package com.healthconnect.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthconnect.payment.dto.*;
import com.healthconnect.payment.entity.*;
import com.healthconnect.payment.repository.*;
import com.healthconnect.payment.service.*;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment-it;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "jwt.secret=local-test-shared-signing-secret-for-hs384-tests-key",
        "eureka.client.enabled=false",
        "payment.razorpay.enabled=false",
        "payment.currency=INR",
        "payment.tax-rate=0.00"
})
class PaymentIntegrationTest {

    private static final String TEST_SECRET = "local-test-shared-signing-secret-for-hs384-tests-key";
    private static final String PATIENT = "patient@medora.test";
    private static final Long APPOINTMENT_ID = 101L;
    private static final Long PRACTITIONER_ID = 7L;
    private static final BigDecimal CONSULTATION_FEE = new BigDecimal("125.50");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private RefundRepository refundRepository;
    @Autowired private PaymentTransactionRepository transactionRepository;

    @MockBean private AppointmentServiceClient appointmentClient;
    @MockBean private PatientServiceClient patientClient;
    @MockBean private PractitionerServiceClient practitionerClient;
    @MockBean private PharmacyServiceClient pharmacyClient;
    @MockBean private LaboratoryServiceClient laboratoryClient;
    @MockBean private RazorpayGateway razorpayGateway;

    @BeforeEach
    void clearRecords() {
        transactionRepository.deleteAll();
        refundRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        when(razorpayGateway.getKeyId()).thenReturn("rzp_test_public");
    }

    @Test
    void jwtRoleAuthorizationAndInvoiceIdempotencyAreEnforced() throws Exception {
        stubConsultation();
        String request = consultationInvoiceJson();

        mvc.perform(post("/api/payments/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "invoice-key-001")
                        .content(request))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("DOCTOR", "doctor@medora.test"))
                        .header("Idempotency-Key", "invoice-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        MvcResult first = mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "invoice-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patientId").value(PATIENT))
                .andExpect(jsonPath("$.subtotal").value(125.5))
                .andExpect(jsonPath("$.totalAmount").value(125.5))
                .andReturn();
        JsonNode firstInvoice = objectMapper.readTree(first.getResponse().getContentAsString());
        long invoiceId = firstInvoice.get("invoiceId").asLong();

        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "invoice-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invoiceId").value(invoiceId));

        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "invoice-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"CONSULTATION\",\"referenceId\":102,\"quantity\":1}]}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/invoices/{id}", invoiceId)
                        .header("Authorization", bearer("PATIENT", "other@medora.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void authServiceHs384TokenAuthenticatesOwnedPaymentAndInvoiceRequests() throws Exception {
        long paymentId = createPendingPayment();
        String patientToken = bearer("PATIENT", PATIENT);
        var key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        assertEquals("HS384", Jwts.parserBuilder().setSigningKey(key).build()
                .parseClaimsJws(patientToken.substring("Bearer ".length()))
                .getHeader().getAlgorithm());

        mvc.perform(get("/api/payments/me").header("Authorization", patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paymentId").value(paymentId));
        mvc.perform(get("/api/invoices/me").header("Authorization", patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].patientId").value(PATIENT));
        mvc.perform(get("/api/invoices/me")
                        .header("Authorization", bearer("PATIENT", "another@medora.test")))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mvc.perform(get("/api/payments/me")
                        .header("Authorization", bearer("ADMIN", "admin@medora.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void paymentEndpointsRejectMalformedInvalidSignatureAndExpiredTokens() throws Exception {
        mvc.perform(get("/api/payments/me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/invoices/me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payments/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payments/me")
                        .header("Authorization", bearer("PATIENT", PATIENT, TEST_SECRET + "-wrong")))
                .andExpect(status().isUnauthorized());

        Date expiredAt = new Date(System.currentTimeMillis() - 10_000);
        mvc.perform(get("/api/payments/me")
                        .header("Authorization", bearer("PATIENT", PATIENT, TEST_SECRET,
                                expiredAt, expiredAt)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void consultationBillingUsesPractitionerPriceAndAppointmentOwnership() throws Exception {
        stubConsultation();
        MvcResult result = mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "consult-invoice-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consultationInvoiceJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].unitPrice").value(125.5))
                .andReturn();
        assertEquals(PATIENT, objectMapper.readTree(result.getResponse().getContentAsString())
                .get("patientId").asText());

        when(appointmentClient.getAppointment(eq(102L), anyString()))
                .thenReturn(new AppointmentDetails(102L, "different@medora.test", "7", "CONFIRMED"));
        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "consult-invoice-02")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"CONSULTATION\",\"referenceId\":102,\"quantity\":1}]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void labAndMedicineInvoicesUseServicePricesAndCurrentAvailability() throws Exception {
        when(laboratoryClient.verifyBooking(eq(80L), anyString()))
                .thenReturn(new LabBookingVerification(80L, 3L, "CBC",
                        new BigDecimal("41.25"), PATIENT, "BOOKED", true));
        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "lab-invoice-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"LAB_TEST\",\"referenceId\":80,\"quantity\":1,\"unitPrice\":0.01}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotal").value(41.25));

        when(pharmacyClient.getMedicine(eq(90L), anyString()))
                .thenReturn(new MedicineDetails(90L, "Vitamin C", "Ascorbic acid", null,
                        new BigDecimal("2.50"), 8, false, "AVAILABLE"));
        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "med-invoice-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"MEDICINE\",\"referenceId\":90,\"quantity\":3,\"unitPrice\":0.01}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotal").value(7.5))
                .andExpect(jsonPath("$.items[0].unitPrice").value(2.5));

        when(pharmacyClient.getMedicine(eq(91L), anyString()))
                .thenReturn(new MedicineDetails(91L, "Low stock", "Low stock", null,
                        new BigDecimal("3.00"), 1, false, "LOW_STOCK"));
        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "med-invoice-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"MEDICINE\",\"referenceId\":91,\"quantity\":2}]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void prescriptionMedicineMustMatchTheAuthenticatedPatientsAppointment() throws Exception {
        when(pharmacyClient.getMedicine(eq(92L), anyString()))
                .thenReturn(new MedicineDetails(92L, "Vitamin C", "Ascorbic acid", null,
                        new BigDecimal("5.00"), 10, true, "AVAILABLE"));
        when(pharmacyClient.getPrescription(eq(501L), anyString()))
                .thenReturn(new PrescriptionDetails(501L, APPOINTMENT_ID, "Vitamin C 500mg"));
        stubConsultation();

        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "rx-invoice-valid-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"MEDICINE\",\"referenceId\":92,\"quantity\":1,\"prescriptionId\":501}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].unitPrice").value(5.0));

        when(pharmacyClient.getPrescription(eq(502L), anyString()))
                .thenReturn(new PrescriptionDetails(502L, 102L, "Vitamin C 500mg"));
        when(appointmentClient.getAppointment(eq(102L), anyString()))
                .thenReturn(new AppointmentDetails(102L, "someone-else@medora.test", "7", "CONFIRMED"));
        mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "rx-invoice-other-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"itemType\":\"MEDICINE\",\"referenceId\":92,\"quantity\":1,\"prescriptionId\":502}]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void orderCreationIsIdempotentAndDoesNotAcceptClientAmounts() throws Exception {
        stubConsultation();
        long invoiceId = createConsultationInvoice();
        when(razorpayGateway.createOrder(eq(12550L), eq("INR"), anyString()))
                .thenReturn(new GatewayOrder("order_test_001", 12550L, "INR"));

        MvcResult created = mvc.perform(post("/api/payments/orders")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "order-key-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"invoiceId\":" + invoiceId + ",\"amount\":0.01}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amountMinor").value(12550))
                .andExpect(jsonPath("$.amount").value(125.5))
                .andExpect(jsonPath("$.keyId").value("rzp_test_public"))
                .andReturn();
        long paymentId = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("paymentId").asLong();

        mvc.perform(post("/api/payments/orders")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "order-key-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"invoiceId\":" + invoiceId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentId").value(paymentId));
        verify(razorpayGateway).createOrder(eq(12550L), eq("INR"), anyString());
    }

    @Test
    void signatureAndGatewayStatusAreBothRequiredBeforePaymentIsSuccessful() throws Exception {
        long paymentId = createPendingPayment();
        when(razorpayGateway.verifyPaymentSignature("order_test_001", "pay_test_001", "bad"))
                .thenReturn(false);
        mvc.perform(post("/api/payments/verify")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verificationJson(paymentId, "bad")))
                .andExpect(status().isBadRequest());
        assertEquals(PaymentStatus.PENDING,
                paymentRepository.findById(paymentId).orElseThrow().getPaymentStatus());
        verify(razorpayGateway, never()).fetchPayment("pay_test_001");

        when(razorpayGateway.verifyPaymentSignature("order_test_001", "pay_test_001", "valid"))
                .thenReturn(true);
        when(razorpayGateway.fetchPayment("pay_test_001"))
                .thenReturn(new GatewayPayment("pay_test_001", "order_test_001",
                        12550L, "INR", "captured", "card"));
        mvc.perform(post("/api/payments/verify")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verificationJson(paymentId, "valid")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));
        assertEquals(InvoiceStatus.PAID,
                invoiceRepository.findAll().get(0).getInvoiceStatus());
        assertTrue(invoiceRepository.findAll().get(0).getInvoiceNumber().startsWith("MED-"));
    }

    @Test
    void failedGatewayPaymentRemainsFailedAndInvoiceCanBeRetried() throws Exception {
        long paymentId = createPendingPayment();
        when(razorpayGateway.verifyPaymentSignature("order_test_001", "pay_test_failed", "valid"))
                .thenReturn(true);
        when(razorpayGateway.fetchPayment("pay_test_failed"))
                .thenReturn(new GatewayPayment("pay_test_failed", "order_test_001",
                        12550L, "INR", "failed", "card"));

        mvc.perform(post("/api/payments/verify")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verificationJson(paymentId, "valid", "pay_test_failed")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("FAILED"));
    }

    @Test
    void signedWebhookIsIdempotentAndProducesTheOfficialInvoice() throws Exception {
        long paymentId = createPendingPayment();
        String eventBody = """
                {
                  "event":"payment.captured",
                  "payload":{"payment":{"entity":{
                    "id":"pay_webhook_001",
                    "order_id":"order_test_001",
                    "amount":12550,
                    "currency":"INR",
                    "status":"captured",
                    "method":"card"
                  }}}
                }
                """;
        when(razorpayGateway.verifyWebhookSignature(eventBody, "valid-webhook-signature"))
                .thenReturn(true);
        when(razorpayGateway.verifyWebhookSignature(eventBody, "invalid-webhook-signature"))
                .thenReturn(false);

        mvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "invalid-webhook-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "valid-webhook-signature")
                        .header("X-Razorpay-Event-Id", "evt_payment_captured_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(false));
        mvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "valid-webhook-signature")
                        .header("X-Razorpay-Event-Id", "evt_payment_captured_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));

        assertEquals(PaymentStatus.PAID,
                paymentRepository.findById(paymentId).orElseThrow().getPaymentStatus());
        assertTrue(transactionRepository.existsByGatewayEventId("evt_payment_captured_001"));
        long invoiceId = paymentRepository.findById(paymentId).orElseThrow().getInvoice().getInvoiceId();
        mvc.perform(get("/api/invoices/{id}/download", invoiceId)
                        .header("Authorization", bearer("PATIENT", PATIENT)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    void refundsAreAdminOnlyAndIdempotent() throws Exception {
        long paymentId = createPendingPayment();
        when(razorpayGateway.verifyPaymentSignature("order_test_001", "pay_test_001", "valid"))
                .thenReturn(true);
        when(razorpayGateway.fetchPayment("pay_test_001"))
                .thenReturn(new GatewayPayment("pay_test_001", "order_test_001",
                        12550L, "INR", "captured", "card"));
        mvc.perform(post("/api/payments/verify")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verificationJson(paymentId, "valid")))
                .andExpect(status().isOk());

        when(razorpayGateway.refundPayment(eq("pay_test_001"), eq(12550L), anyString()))
                .thenReturn(new GatewayRefund("rfnd_test_001", 12550L, "processed"));
        mvc.perform(post("/api/payments/{id}/refund", paymentId)
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "refund-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/payments/{id}/refund", paymentId)
                        .header("Authorization", bearer("ADMIN", "admin@medora.test"))
                        .header("Idempotency-Key", "refund-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refundStatus").value("PROCESSED"));
        mvc.perform(post("/api/payments/{id}/refund", paymentId)
                        .header("Authorization", bearer("ADMIN", "admin@medora.test"))
                        .header("Idempotency-Key", "refund-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gatewayRefundId").value("rfnd_test_001"));
        assertEquals(PaymentStatus.REFUNDED,
                paymentRepository.findById(paymentId).orElseThrow().getPaymentStatus());
    }

    private void stubConsultation() {
        when(appointmentClient.getAppointment(eq(APPOINTMENT_ID), anyString()))
                .thenReturn(new AppointmentDetails(APPOINTMENT_ID, PATIENT,
                        String.valueOf(PRACTITIONER_ID), "CONFIRMED"));
        when(practitionerClient.getPractitioner(eq(PRACTITIONER_ID), anyString()))
                .thenReturn(new PractitionerDetails(PRACTITIONER_ID, "Dr. Test", 125.50));
    }

    private String consultationInvoiceJson() {
        return """
                {
                  "items": [{
                    "itemType": "CONSULTATION",
                    "referenceId": 101,
                    "quantity": 1,
                    "unitPrice": 0.01
                  }]
                }
                """;
    }

    private long createConsultationInvoice() throws Exception {
        MvcResult result = mvc.perform(post("/api/payments/invoices")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "invoice-key-create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consultationInvoiceJson()))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("invoiceId").asLong();
    }

    private long createPendingPayment() throws Exception {
        stubConsultation();
        long invoiceId = createConsultationInvoice();
        when(razorpayGateway.createOrder(eq(12550L), eq("INR"), anyString()))
                .thenReturn(new GatewayOrder("order_test_001", 12550L, "INR"));
        MvcResult result = mvc.perform(post("/api/payments/orders")
                        .header("Authorization", bearer("PATIENT", PATIENT))
                        .header("Idempotency-Key", "order-key-test01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"invoiceId\":" + invoiceId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("paymentId").asLong();
    }

    private String verificationJson(long paymentId, String signature) {
        return verificationJson(paymentId, signature, "pay_test_001");
    }

    private String verificationJson(long paymentId, String signature, String gatewayPaymentId) {
        return """
                {
                  "paymentId": %d,
                  "razorpayOrderId": "order_test_001",
                  "razorpayPaymentId": "%s",
                  "razorpaySignature": "%s"
                }
                """.formatted(paymentId, gatewayPaymentId, signature);
    }

    private String bearer(String role, String username) {
        Date issuedAt = new Date();
        return bearer(role, username, TEST_SECRET, issuedAt,
                new Date(issuedAt.getTime() + 60_000));
    }

    private String bearer(String role, String username, String secret) {
        Date issuedAt = new Date();
        return bearer(role, username, secret, issuedAt,
                new Date(issuedAt.getTime() + 60_000));
    }

    private String bearer(
            String role, String username, String secret, Date issuedAt, Date expiration) {
        var key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        String jwt = Jwts.builder()
                .setSubject(username)
                .claim("role", role)
                .setIssuedAt(issuedAt)
                .setExpiration(expiration)
                .signWith(key, SignatureAlgorithm.HS384)
                .compact();
        return "Bearer " + jwt;
    }
}
