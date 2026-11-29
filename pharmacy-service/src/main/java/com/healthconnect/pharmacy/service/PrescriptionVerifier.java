package com.healthconnect.pharmacy.service;

import com.healthconnect.pharmacy.dto.PrescriptionDetails;

public interface PrescriptionVerifier {

    PrescriptionDetails getPrescription(Long prescriptionId);
}
