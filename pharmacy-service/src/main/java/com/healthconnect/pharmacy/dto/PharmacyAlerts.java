package com.healthconnect.pharmacy.dto;

import com.healthconnect.pharmacy.entity.Medicine;
import com.healthconnect.pharmacy.entity.MedicineBatch;
import java.util.List;

public record PharmacyAlerts(
        List<Medicine> lowStock,
        List<MedicineBatch> expiring,
        int expiryAlertDays
) {}
