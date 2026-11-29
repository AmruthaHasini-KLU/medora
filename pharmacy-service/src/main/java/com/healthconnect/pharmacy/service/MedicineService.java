package com.healthconnect.pharmacy.service;

import com.healthconnect.pharmacy.dto.BatchRequest;
import com.healthconnect.pharmacy.dto.DispenseRequest;
import com.healthconnect.pharmacy.dto.MedicineRequest;
import com.healthconnect.pharmacy.dto.PharmacyAlerts;
import com.healthconnect.pharmacy.dto.PrescriptionDetails;
import com.healthconnect.pharmacy.dto.StockAdjustmentRequest;
import com.healthconnect.pharmacy.entity.Dispensation;
import com.healthconnect.pharmacy.entity.Medicine;
import com.healthconnect.pharmacy.entity.MedicineAudit;
import com.healthconnect.pharmacy.entity.MedicineBatch;
import com.healthconnect.pharmacy.repository.DispensationRepository;
import com.healthconnect.pharmacy.repository.MedicineAuditRepository;
import com.healthconnect.pharmacy.repository.MedicineBatchRepository;
import com.healthconnect.pharmacy.repository.MedicineRepository;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MedicineService {

    private final MedicineRepository medicineRepository;
    private final MedicineBatchRepository batchRepository;
    private final MedicineAuditRepository auditRepository;
    private final DispensationRepository dispensationRepository;
    private final PrescriptionVerifier prescriptionVerifier;
    private final int expiryAlertDays;

    public MedicineService(
            MedicineRepository medicineRepository,
            MedicineBatchRepository batchRepository,
            MedicineAuditRepository auditRepository,
            DispensationRepository dispensationRepository,
            PrescriptionVerifier prescriptionVerifier,
            @Value("${pharmacy.expiry-alert-days:30}") int expiryAlertDays) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.auditRepository = auditRepository;
        this.dispensationRepository = dispensationRepository;
        this.prescriptionVerifier = prescriptionVerifier;
        this.expiryAlertDays = expiryAlertDays;
    }

    @Transactional(readOnly = true)
    public List<Medicine> getMedicines() {
        return medicineRepository.findAll().stream()
                .map(this::recalculateInventory)
                .toList();
    }

    @Transactional(readOnly = true)
    public Medicine getMedicine(Long medicineId) {
        return recalculateInventory(requireMedicine(medicineId));
    }

    @Transactional
    public Medicine createMedicine(MedicineRequest request, String actor) {
        Medicine medicine = new Medicine();
        applyRequest(medicine, request);
        medicine.setAvailableStock(0);
        medicine.setAvailabilityStatus("OUT_OF_STOCK");
        medicine.setLastUpdatedAt(LocalDateTime.now());
        medicine.setUpdatedBy(actor);
        Medicine saved = medicineRepository.save(medicine);
        audit(saved, actor, "MEDICINE_CREATED", null,
                "name=" + saved.getMedicineName()
                        + "; genericName=" + saved.getGenericName()
                        + "; brandName=" + saved.getBrandName()
                        + "; category=" + saved.getCategory()
                        + "; description=" + saved.getDescription()
                        + "; strength=" + saved.getStrength()
                        + "; dosageForm=" + saved.getDosageForm()
                        + "; manufacturer=" + saved.getManufacturer()
                        + "; unitPrice=" + saved.getUnitPrice()
                        + "; minimumStock=" + saved.getMinimumStock()
                        + "; requiresPrescription=" + saved.isRequiresPrescription());
        audit(saved, actor, "unitPrice", null, saved.getUnitPrice());
        return saved;
    }

    @Transactional
    public Medicine updateMedicine(Long medicineId, MedicineRequest request, String actor) {
        Medicine medicine = requireMedicineForUpdate(medicineId);
        updateField(medicine, actor, "medicineName", medicine.getMedicineName(), request.medicineName(),
                medicine::setMedicineName);
        updateField(medicine, actor, "genericName", medicine.getGenericName(), request.genericName(),
                medicine::setGenericName);
        updateField(medicine, actor, "brandName", medicine.getBrandName(), request.brandName(),
                medicine::setBrandName);
        updateField(medicine, actor, "category", medicine.getCategory(), request.category(),
                medicine::setCategory);
        updateField(medicine, actor, "description", medicine.getDescription(), request.description(),
                medicine::setDescription);
        updateField(medicine, actor, "strength", medicine.getStrength(), request.strength(),
                medicine::setStrength);
        updateField(medicine, actor, "dosageForm", medicine.getDosageForm(), request.dosageForm(),
                medicine::setDosageForm);
        updateField(medicine, actor, "manufacturer", medicine.getManufacturer(), request.manufacturer(),
                medicine::setManufacturer);
        updateField(medicine, actor, "unitPrice", medicine.getUnitPrice(), request.unitPrice(),
                medicine::setUnitPrice);
        updateField(medicine, actor, "minimumStock", medicine.getMinimumStock(), request.minimumStock(),
                medicine::setMinimumStock);
        updateField(medicine, actor, "requiresPrescription", medicine.isRequiresPrescription(),
                request.requiresPrescription(), medicine::setRequiresPrescription);
        refreshInventory(medicine, actor);
        return medicineRepository.save(medicine);
    }

    @Transactional
    public MedicineBatch addBatch(Long medicineId, BatchRequest request, String actor) {
        Medicine medicine = requireMedicineForUpdate(medicineId);
        MedicineBatch batch = new MedicineBatch();
        batch.setMedicine(medicine);
        batch.setBatchNumber(request.batchNumber().trim());
        batch.setExpiryDate(request.expiryDate());
        batch.setStockQuantity(request.quantity());
        batch.setCreatedAt(LocalDateTime.now());
        MedicineBatch savedBatch = batchRepository.save(batch);
        audit(medicine, actor, "batch:" + savedBatch.getBatchNumber(), null,
                savedBatch.getStockQuantity() + " units; expires " + savedBatch.getExpiryDate());
        int oldAvailableStock = medicine.getAvailableStock();
        String oldSummaryBatch = medicine.getBatchNumber();
        LocalDate oldSummaryExpiry = medicine.getExpiryDate();
        refreshInventory(medicine, actor);
        if (oldAvailableStock != medicine.getAvailableStock()) {
            audit(medicine, actor, "availableStock", oldAvailableStock, medicine.getAvailableStock());
        }
        if (!Objects.equals(oldSummaryBatch, medicine.getBatchNumber())) {
            audit(medicine, actor, "batchNumber", oldSummaryBatch, medicine.getBatchNumber());
        }
        if (!Objects.equals(oldSummaryExpiry, medicine.getExpiryDate())) {
            audit(medicine, actor, "expiryDate", oldSummaryExpiry, medicine.getExpiryDate());
        }
        medicineRepository.save(medicine);
        return savedBatch;
    }

    @Transactional
    public MedicineBatch adjustBatchStock(
            Long medicineId, String batchNumber, StockAdjustmentRequest request, String actor) {
        if (request.quantityDelta() == 0) {
            throw new IllegalArgumentException("Stock adjustment must not be zero.");
        }
        Medicine medicine = requireMedicineForUpdate(medicineId);
        MedicineBatch batch = batchRepository
                .findByMedicineAndBatchNumberForUpdate(medicineId, batchNumber)
                .orElseThrow(() -> new EntityNotFoundException("Medicine batch not found."));
        int oldQuantity = batch.getStockQuantity();
        int newQuantity = oldQuantity + request.quantityDelta();
        if (newQuantity < 0) {
            throw new IllegalArgumentException("Stock adjustment cannot reduce a batch below zero.");
        }
        batch.setStockQuantity(newQuantity);
        batchRepository.save(batch);
        audit(medicine, actor, "batchStock:" + batchNumber, oldQuantity, newQuantity);
        audit(medicine, actor, "stockAdjustmentReason:" + batchNumber, null, request.reason().trim());

        int oldAvailableStock = medicine.getAvailableStock();
        String oldSummaryBatch = medicine.getBatchNumber();
        LocalDate oldSummaryExpiry = medicine.getExpiryDate();
        refreshInventory(medicine, actor);
        if (oldAvailableStock != medicine.getAvailableStock()) {
            audit(medicine, actor, "availableStock", oldAvailableStock, medicine.getAvailableStock());
        }
        if (!Objects.equals(oldSummaryBatch, medicine.getBatchNumber())) {
            audit(medicine, actor, "batchNumber", oldSummaryBatch, medicine.getBatchNumber());
        }
        if (!Objects.equals(oldSummaryExpiry, medicine.getExpiryDate())) {
            audit(medicine, actor, "expiryDate", oldSummaryExpiry, medicine.getExpiryDate());
        }
        medicineRepository.save(medicine);
        return batch;
    }

    @Transactional(readOnly = true)
    public List<MedicineBatch> getBatches(Long medicineId) {
        requireMedicine(medicineId);
        return batchRepository.findByMedicineMedicineIdOrderByExpiryDateAsc(medicineId);
    }

    @Transactional(readOnly = true)
    public List<MedicineAudit> getAuditHistory(Long medicineId) {
        requireMedicine(medicineId);
        return auditRepository.findByMedicineIdOrderByChangedAtDesc(medicineId);
    }

    @Transactional(readOnly = true)
    public PharmacyAlerts getAlerts() {
        LocalDate today = LocalDate.now();
        List<Medicine> lowStock = medicineRepository.findAll().stream()
                .map(this::recalculateInventory)
                .filter(medicine -> medicine.getAvailableStock() <= medicine.getMinimumStock())
                .toList();
        List<MedicineBatch> expiring = batchRepository
                .findByStockQuantityGreaterThanAndExpiryDateLessThanEqualOrderByExpiryDateAsc(
                        0, today.plusDays(expiryAlertDays));
        return new PharmacyAlerts(lowStock, expiring, expiryAlertDays);
    }

    @Transactional
    public Dispensation dispense(DispenseRequest request, String actor) {
        Medicine medicine = requireMedicineForUpdate(request.medicineId());
        if (medicine.isRequiresPrescription() && request.prescriptionId() == null) {
            throw new IllegalArgumentException("A prescription is required for this medicine.");
        }
        if (request.prescriptionId() != null) {
            verifyPrescription(request.prescriptionId(), medicine);
        }

        List<MedicineBatch> batches = batchRepository.findSellableBatchesForUpdate(
                medicine.getMedicineId(), LocalDate.now());
        int sellableStock = batches.stream().mapToInt(MedicineBatch::getStockQuantity).sum();
        if (sellableStock < request.units()) {
            throw new IllegalArgumentException("Insufficient unexpired stock for this medicine.");
        }

        int remaining = request.units();
        for (MedicineBatch batch : batches) {
            int deducted = Math.min(batch.getStockQuantity(), remaining);
            if (deducted == 0) {
                continue;
            }
            int oldQuantity = batch.getStockQuantity();
            batch.setStockQuantity(oldQuantity - deducted);
            batchRepository.save(batch);
            audit(medicine, actor, "batchStock:" + batch.getBatchNumber(),
                    oldQuantity, batch.getStockQuantity());
            remaining -= deducted;
            if (remaining == 0) {
                break;
            }
        }

        int oldAvailableStock = medicine.getAvailableStock();
        refreshInventory(medicine, actor);
        if (oldAvailableStock != medicine.getAvailableStock()) {
            audit(medicine, actor, "availableStock", oldAvailableStock, medicine.getAvailableStock());
        }
        medicineRepository.save(medicine);

        Dispensation dispensation = new Dispensation();
        dispensation.setMedicineId(medicine.getMedicineId());
        dispensation.setMedicineName(medicine.getMedicineName());
        dispensation.setPrescriptionId(request.prescriptionId());
        dispensation.setUnits(request.units());
        dispensation.setDispensedBy(actor);
        dispensation.setDispensedAt(LocalDateTime.now());
        return dispensationRepository.save(dispensation);
    }

    @Transactional(readOnly = true)
    public List<Dispensation> getDispensations() {
        return dispensationRepository.findAllByOrderByDispensedAtDesc();
    }

    private void verifyPrescription(Long prescriptionId, Medicine medicine) {
        PrescriptionDetails prescription = prescriptionVerifier.getPrescription(prescriptionId);
        if (prescription == null || prescription.medicationDetails() == null) {
            throw new IllegalArgumentException("Prescription was not found or has no medication details.");
        }
        String prescribedMedication = prescription.medicationDetails().toLowerCase(Locale.ROOT);
        boolean matches = java.util.Arrays.asList(
                        medicine.getMedicineName(), medicine.getGenericName(), medicine.getBrandName())
                .stream()
                .filter(Objects::nonNull)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .anyMatch(prescribedMedication::contains);
        if (!matches) {
            throw new IllegalArgumentException("The selected medicine is not listed on this prescription.");
        }
    }

    private void applyRequest(Medicine medicine, MedicineRequest request) {
        medicine.setMedicineName(request.medicineName().trim());
        medicine.setGenericName(request.genericName().trim());
        medicine.setBrandName(trimToNull(request.brandName()));
        medicine.setCategory(trimToNull(request.category()));
        medicine.setDescription(trimToNull(request.description()));
        medicine.setStrength(trimToNull(request.strength()));
        medicine.setDosageForm(trimToNull(request.dosageForm()));
        medicine.setManufacturer(trimToNull(request.manufacturer()));
        medicine.setUnitPrice(request.unitPrice());
        medicine.setMinimumStock(request.minimumStock());
        medicine.setRequiresPrescription(request.requiresPrescription());
    }

    private void refreshInventory(Medicine medicine, String actor) {
        recalculateInventory(medicine);
        medicine.setLastUpdatedAt(LocalDateTime.now());
        medicine.setUpdatedBy(actor);
    }

    private Medicine recalculateInventory(Medicine medicine) {
        LocalDate today = LocalDate.now();
        List<MedicineBatch> batches = batchRepository.findByMedicineMedicineIdOrderByExpiryDateAsc(
                medicine.getMedicineId());
        int available = batches.stream()
                .filter(batch -> !batch.getExpiryDate().isBefore(today))
                .mapToInt(MedicineBatch::getStockQuantity)
                .sum();
        medicine.setAvailableStock(available);
        MedicineBatch earliestSellable = batches.stream()
                .filter(batch -> batch.getStockQuantity() > 0 && !batch.getExpiryDate().isBefore(today))
                .findFirst()
                .orElse(null);
        medicine.setBatchNumber(earliestSellable == null ? null : earliestSellable.getBatchNumber());
        medicine.setExpiryDate(earliestSellable == null ? null : earliestSellable.getExpiryDate());
        if (available == 0) {
            boolean hasExpiredStock = batches.stream()
                    .anyMatch(batch -> batch.getStockQuantity() > 0 && batch.getExpiryDate().isBefore(today));
            medicine.setAvailabilityStatus(hasExpiredStock ? "EXPIRED" : "OUT_OF_STOCK");
        } else if (available <= medicine.getMinimumStock()) {
            medicine.setAvailabilityStatus("LOW_STOCK");
        } else {
            medicine.setAvailabilityStatus("AVAILABLE");
        }
        return medicine;
    }

    private Medicine requireMedicine(Long medicineId) {
        return medicineRepository.findById(medicineId)
                .orElseThrow(() -> new EntityNotFoundException("Medicine not found."));
    }

    private Medicine requireMedicineForUpdate(Long medicineId) {
        return medicineRepository.findByIdForUpdate(medicineId)
                .orElseThrow(() -> new EntityNotFoundException("Medicine not found."));
    }

    private void audit(Medicine medicine, String actor, String field, Object oldValue, Object newValue) {
        MedicineAudit audit = new MedicineAudit();
        audit.setMedicineId(medicine.getMedicineId());
        audit.setChangedField(field);
        audit.setOldValue(oldValue == null ? null : oldValue.toString());
        audit.setNewValue(newValue == null ? null : newValue.toString());
        audit.setChangedAt(LocalDateTime.now());
        audit.setChangedBy(actor);
        auditRepository.save(audit);
    }

    private <T> void updateField(
            Medicine medicine, String actor, String field, T oldValue, T newValue,
            java.util.function.Consumer<T> setter) {
        if (!Objects.equals(oldValue, newValue)) {
            setter.accept(newValue);
            audit(medicine, actor, field, oldValue, newValue);
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
