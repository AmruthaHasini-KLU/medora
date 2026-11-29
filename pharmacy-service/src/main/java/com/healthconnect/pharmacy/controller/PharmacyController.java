package com.healthconnect.pharmacy.controller;

import com.healthconnect.pharmacy.dto.BatchRequest;
import com.healthconnect.pharmacy.dto.DispenseRequest;
import com.healthconnect.pharmacy.dto.MedicineRequest;
import com.healthconnect.pharmacy.dto.PharmacyAlerts;
import com.healthconnect.pharmacy.dto.StockAdjustmentRequest;
import com.healthconnect.pharmacy.entity.Dispensation;
import com.healthconnect.pharmacy.entity.Medicine;
import com.healthconnect.pharmacy.entity.MedicineAudit;
import com.healthconnect.pharmacy.entity.MedicineBatch;
import com.healthconnect.pharmacy.service.MedicineService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pharmacy")
public class PharmacyController {

    private final MedicineService medicineService;

    public PharmacyController(MedicineService medicineService) {
        this.medicineService = medicineService;
    }

    @GetMapping("/medicines")
    public List<Medicine> getMedicines() {
        return medicineService.getMedicines();
    }

    @GetMapping("/medicines/{medicineId}")
    public Medicine getMedicine(@PathVariable Long medicineId) {
        return medicineService.getMedicine(medicineId);
    }

    @PostMapping("/medicines")
    @ResponseStatus(HttpStatus.CREATED)
    public Medicine createMedicine(@Valid @RequestBody MedicineRequest request, java.security.Principal principal) {
        return medicineService.createMedicine(request, principal.getName());
    }

    @PutMapping("/medicines/{medicineId}")
    public Medicine updateMedicine(
            @PathVariable Long medicineId, @Valid @RequestBody MedicineRequest request,
            java.security.Principal principal) {
        return medicineService.updateMedicine(medicineId, request, principal.getName());
    }

    @GetMapping("/medicines/{medicineId}/batches")
    public List<MedicineBatch> getBatches(@PathVariable Long medicineId) {
        return medicineService.getBatches(medicineId);
    }

    @PostMapping("/medicines/{medicineId}/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicineBatch addBatch(
            @PathVariable Long medicineId, @Valid @RequestBody BatchRequest request,
            java.security.Principal principal) {
        return medicineService.addBatch(medicineId, request, principal.getName());
    }

    @PostMapping("/medicines/{medicineId}/batches/{batchNumber}/adjustments")
    public MedicineBatch adjustBatchStock(
            @PathVariable Long medicineId,
            @PathVariable String batchNumber,
            @Valid @RequestBody StockAdjustmentRequest request,
            java.security.Principal principal) {
        return medicineService.adjustBatchStock(medicineId, batchNumber, request, principal.getName());
    }

    @GetMapping("/medicines/{medicineId}/audit")
    public List<MedicineAudit> getAuditHistory(@PathVariable Long medicineId) {
        return medicineService.getAuditHistory(medicineId);
    }

    @GetMapping("/alerts")
    public PharmacyAlerts getAlerts() {
        return medicineService.getAlerts();
    }

    @PostMapping("/dispensations")
    @ResponseStatus(HttpStatus.CREATED)
    public Dispensation dispense(
            @Valid @RequestBody DispenseRequest request, java.security.Principal principal) {
        return medicineService.dispense(request, principal.getName());
    }

    @GetMapping("/dispensations")
    public List<Dispensation> getDispensations() {
        return medicineService.getDispensations();
    }
}
