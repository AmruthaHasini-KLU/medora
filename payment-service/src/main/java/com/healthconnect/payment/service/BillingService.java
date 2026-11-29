package com.healthconnect.payment.service;

import com.healthconnect.payment.dto.*;
import com.healthconnect.payment.entity.*;
import com.healthconnect.payment.repository.InvoiceRepository;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BillingService {

    private final InvoiceRepository invoiceRepository;
    private final AppointmentServiceClient appointmentClient;
    private final PatientServiceClient patientClient;
    private final PractitionerServiceClient practitionerClient;
    private final PharmacyServiceClient pharmacyClient;
    private final LaboratoryServiceClient laboratoryClient;
    private final InvoicePdfGenerator invoicePdfGenerator;
    private final BigDecimal taxRate;
    private final String currency;

    public BillingService(
            InvoiceRepository invoiceRepository,
            AppointmentServiceClient appointmentClient,
            PatientServiceClient patientClient,
            PractitionerServiceClient practitionerClient,
            PharmacyServiceClient pharmacyClient,
            LaboratoryServiceClient laboratoryClient,
            InvoicePdfGenerator invoicePdfGenerator,
            @Value("${payment.tax-rate}") BigDecimal taxRate,
            @Value("${payment.currency}") String currency) {
        this.invoiceRepository = invoiceRepository;
        this.appointmentClient = appointmentClient;
        this.patientClient = patientClient;
        this.practitionerClient = practitionerClient;
        this.pharmacyClient = pharmacyClient;
        this.laboratoryClient = laboratoryClient;
        this.invoicePdfGenerator = invoicePdfGenerator;
        if (taxRate.signum() < 0 || taxRate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("payment.tax-rate must be between 0 and 1.");
        }
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("payment.currency must be a three-letter uppercase currency code.");
        }
        this.taxRate = taxRate;
        this.currency = currency;
    }

    @Transactional
    public InvoiceResponse createInvoice(
            InvoiceRequest request, String patientId, String idempotencyKey, String token) {
        validateIdempotencyKey(idempotencyKey);
        String fingerprint = fingerprint(request.items());
        var existing = invoiceRepository.findByPatientIdAndIdempotencyKey(patientId, idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().getRequestFingerprint().equals(fingerprint)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This idempotency key was already used for a different invoice request.");
            }
            return toResponse(existing.get());
        }

        Set<String> duplicateKeys = new HashSet<>();
        List<ResolvedLine> resolvedLines = request.items().stream()
                .map(item -> {
                    if (!duplicateKeys.add(item.itemType() + ":" + item.referenceId())) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "An invoice cannot contain the same source item more than once.");
                    }
                    return resolveItem(item, patientId, token);
                })
                .toList();

        BigDecimal subtotal = resolvedLines.stream()
                .map(line -> line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);

        Invoice invoice = new Invoice();
        invoice.setPatientId(patientId);
        invoice.setSubtotal(subtotal);
        invoice.setTax(tax);
        invoice.setTotalAmount(subtotal.add(tax).setScale(2, RoundingMode.HALF_UP));
        invoice.setCurrency(currency);
        invoice.setInvoiceStatus(InvoiceStatus.PENDING);
        invoice.setInvoiceDate(LocalDateTime.now());
        invoice.setIdempotencyKey(idempotencyKey);
        invoice.setRequestFingerprint(fingerprint);
        for (ResolvedLine line : resolvedLines) {
            InvoiceItem item = new InvoiceItem();
            item.setItemType(line.itemType());
            item.setReferenceId(line.referenceId());
            item.setDescription(line.description());
            item.setQuantity(line.quantity());
            item.setUnitPrice(line.unitPrice());
            item.setTotalPrice(line.unitPrice().multiply(BigDecimal.valueOf(line.quantity()))
                    .setScale(2, RoundingMode.HALF_UP));
            item.setPrescriptionId(line.prescriptionId());
            invoice.addItem(item);
        }
        return toResponse(invoiceRepository.save(invoice));
    }

    @Transactional(readOnly = true)
    public Invoice getOwnedInvoice(Long invoiceId, String patientId, boolean isAdmin) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        if (!isAdmin && !invoice.getPatientId().equals(patientId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not authorized to access this invoice.");
        }
        return invoice;
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getOwnedInvoiceResponse(Long invoiceId, String patientId, boolean isAdmin) {
        return toResponse(getOwnedInvoice(invoiceId, patientId, isAdmin));
    }

    @Transactional(readOnly = true)
    public InvoiceDownload downloadInvoice(Long invoiceId, String patientId, boolean isAdmin) {
        InvoiceResponse invoice = toResponse(getOwnedInvoice(invoiceId, patientId, isAdmin));
        if (invoice.invoiceNumber() == null
                || invoice.invoiceStatus() == InvoiceStatus.PENDING
                || invoice.invoiceStatus() == InvoiceStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An official invoice is available only after payment is confirmed.");
        }
        return new InvoiceDownload(invoice.invoiceNumber() + ".pdf",
                invoicePdfGenerator.generate(invoice));
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> getPatientInvoices(String patientId) {
        return invoiceRepository.findByPatientIdOrderByInvoiceDateDesc(patientId).stream()
                .map(BillingService::toResponse)
                .toList();
    }

    public void revalidateInvoice(Invoice invoice, String patientId, String token) {
        for (InvoiceItem item : invoice.getItems()) {
            InvoiceItemRequest request = new InvoiceItemRequest(
                    item.getItemType(), item.getReferenceId(), item.getQuantity(), item.getPrescriptionId());
            ResolvedLine current = resolveItem(request, patientId, token);
            if (current.unitPrice().compareTo(item.getUnitPrice()) != 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A source price changed after invoice creation. Create a new invoice to continue.");
            }
        }
    }

    ResolvedLine resolveItem(InvoiceItemRequest request, String patientId, String token) {
        return switch (request.itemType()) {
            case CONSULTATION -> resolveConsultation(request, patientId, token);
            case LAB_TEST -> resolveLabBooking(request, patientId, token);
            case MEDICINE -> resolveMedicine(request, patientId, token);
        };
    }

    private ResolvedLine resolveConsultation(
            InvoiceItemRequest request, String patientId, String token) {
        if (request.quantity() != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Consultation invoices must have quantity one.");
        }
        AppointmentDetails appointment = appointmentClient.getAppointment(request.referenceId(), token);
        if (!ownsPatientId(appointment.patientId(), patientId, token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The appointment does not belong to the authenticated patient.");
        }
        if (appointment.status() == null
                || Set.of("CANCELLED", "REJECTED", "DECLINED").contains(
                        appointment.status().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cancelled or rejected appointments cannot be billed.");
        }
        Long practitionerId = parseId(appointment.practitionerId(), "Appointment practitioner");
        PractitionerDetails practitioner = practitionerClient.getPractitioner(practitionerId, token);
        BigDecimal fee = BigDecimal.valueOf(practitioner.consultationFee())
                .setScale(2, RoundingMode.HALF_UP);
        return new ResolvedLine(ItemType.CONSULTATION, request.referenceId(), 1,
                "Consultation with " + safeDescription(practitioner.name(), "Practitioner"),
                fee, null);
    }

    private ResolvedLine resolveLabBooking(
            InvoiceItemRequest request, String patientId, String token) {
        if (request.quantity() != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Laboratory bookings must have quantity one.");
        }
        LabBookingVerification booking =
                laboratoryClient.verifyBooking(request.referenceId(), token);
        if (!patientId.equals(booking.patientUsername())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The laboratory booking does not belong to the authenticated patient.");
        }
        if (!booking.payable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This laboratory booking is not payable.");
        }
        return new ResolvedLine(ItemType.LAB_TEST, request.referenceId(), 1,
                "Laboratory test - " + safeDescription(booking.testName(), "Lab test"),
                booking.price().setScale(2, RoundingMode.HALF_UP), null);
    }

    private ResolvedLine resolveMedicine(
            InvoiceItemRequest request, String patientId, String token) {
        MedicineDetails medicine = pharmacyClient.getMedicine(request.referenceId(), token);
        if (request.quantity() > medicine.availableStock()
                || !Set.of("AVAILABLE", "LOW_STOCK").contains(
                        medicine.availabilityStatus() == null
                                ? "" : medicine.availabilityStatus().toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The requested medicine quantity is not currently available.");
        }
        if (medicine.requiresPrescription()) {
            verifyPrescription(request.prescriptionId(), medicine, patientId, token);
        }
        String description = medicine.medicineName()
                + (medicine.genericName() == null ? "" : " (" + medicine.genericName() + ")");
        return new ResolvedLine(ItemType.MEDICINE, request.referenceId(), request.quantity(),
                safeDescription(description, "Medicine"),
                medicine.unitPrice().setScale(2, RoundingMode.HALF_UP), request.prescriptionId());
    }

    private void verifyPrescription(
            Long prescriptionId, MedicineDetails medicine, String patientId, String token) {
        if (prescriptionId == null || prescriptionId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A valid prescriptionId is required for this medicine.");
        }
        PrescriptionDetails prescription = pharmacyClient.getPrescription(prescriptionId, token);
        if (prescription.appointmentId() == null || prescription.medicationDetails() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Prescription ownership or medication could not be verified.");
        }
        AppointmentDetails appointment = appointmentClient.getAppointment(prescription.appointmentId(), token);
        if (!ownsPatientId(appointment.patientId(), patientId, token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The prescription does not belong to the authenticated patient.");
        }
        String prescribed = prescription.medicationDetails().toLowerCase(Locale.ROOT);
        boolean matches = java.util.stream.Stream.of(
                        medicine.medicineName(), medicine.genericName(), medicine.brandName())
                .filter(name -> name != null && !name.isBlank())
                .map(name -> name.toLowerCase(Locale.ROOT))
                .anyMatch(prescribed::contains);
        if (!matches) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The medicine is not listed on the verified prescription.");
        }
    }

    private boolean ownsPatientId(String appointmentPatientId, String patientId, String token) {
        if (appointmentPatientId == null || appointmentPatientId.isBlank()) {
            return false;
        }
        if (appointmentPatientId.equalsIgnoreCase(patientId)) {
            return true;
        }
        try {
            long linkedPatientId = Long.parseLong(appointmentPatientId);
            if (linkedPatientId <= 0) {
                return false;
            }
            PatientDetails patient = patientClient.getPatient(linkedPatientId, token);
            return patient.email() != null && patient.email().equalsIgnoreCase(patientId);
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static Long parseId(String value, String field) {
        try {
            long id = Long.parseLong(value);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // Report the malformed value as an upstream contract error below.
        }
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                field + " identifier from Appointment service is invalid.");
    }

    static void validateIdempotencyKey(String key) {
        if (key == null || !key.matches("[A-Za-z0-9._:-]{8,100}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must be 8-100 safe characters.");
        }
    }

    private static String fingerprint(List<InvoiceItemRequest> items) {
        String canonical = items.stream()
                .map(item -> item.itemType() + ":" + item.referenceId() + ":"
                        + item.quantity() + ":" + item.prescriptionId())
                .sorted()
                .collect(Collectors.joining("|"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private static String safeDescription(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String cleaned = value.replaceAll("[\\r\\n\\t]", " ").trim();
        return cleaned.length() > 450 ? cleaned.substring(0, 450) : cleaned;
    }

    public static InvoiceResponse toResponse(Invoice invoice) {
        List<InvoiceItemResponse> items = invoice.getItems().stream()
                .map(item -> new InvoiceItemResponse(item.getItemId(), item.getItemType(),
                        item.getReferenceId(), item.getDescription(), item.getQuantity(),
                        item.getUnitPrice(), item.getTotalPrice()))
                .toList();
        return new InvoiceResponse(invoice.getInvoiceId(), invoice.getInvoiceNumber(),
                invoice.getPatientId(), invoice.getSubtotal(), invoice.getTax(),
                invoice.getTotalAmount(), invoice.getCurrency(), invoice.getInvoiceStatus(),
                invoice.getInvoiceDate(), items);
    }

    private record ResolvedLine(
            ItemType itemType, Long referenceId, int quantity, String description,
            BigDecimal unitPrice, Long prescriptionId) {}
}
