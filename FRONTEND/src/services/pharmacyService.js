import { apiRequest } from "./apiClient.js";

export const getMedicines = () => apiRequest("/api/pharmacy/medicines");
export const getPharmacyAlerts = () => apiRequest("/api/pharmacy/alerts");
export const getMedicineAudit = (medicineId) =>
  apiRequest(`/api/pharmacy/medicines/${medicineId}/audit`);
export const createMedicine = (medicine) =>
  apiRequest("/api/pharmacy/medicines", { method: "POST", body: JSON.stringify(medicine) });
export const updateMedicine = (medicineId, medicine) =>
  apiRequest(`/api/pharmacy/medicines/${medicineId}`, { method: "PUT", body: JSON.stringify(medicine) });
export const addMedicineBatch = (medicineId, batch) =>
  apiRequest(`/api/pharmacy/medicines/${medicineId}/batches`, { method: "POST", body: JSON.stringify(batch) });
export const adjustMedicineBatch = (medicineId, batchNumber, adjustment) =>
  apiRequest(`/api/pharmacy/medicines/${medicineId}/batches/${encodeURIComponent(batchNumber)}/adjustments`, {
    method: "POST",
    body: JSON.stringify(adjustment),
  });
export const dispenseMedicine = (dispensation) =>
  apiRequest("/api/pharmacy/dispensations", { method: "POST", body: JSON.stringify(dispensation) });
