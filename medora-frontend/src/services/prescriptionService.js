import { apiRequest } from "./apiClient.js";

function mapPrescription(prescription) {
  return {
    ...prescription,
    id: prescription.prescriptionId,
    patientEmail: prescription.patientId,
    doctorEmail: prescription.practitionerEmail,
    medicine: prescription.medicationDetails,
    date: prescription.issuedDate,
  };
}

export async function getPrescriptions() {
  const prescriptions = await apiRequest("/api/prescriptions/me");
  return prescriptions.map(mapPrescription);
}

export async function createPrescription(details) {
  const prescription = await apiRequest("/api/prescriptions", {
    method: "POST",
    body: JSON.stringify({
      appointmentId: Number(details.appointmentId),
      medicationDetails: details.medicationDetails,
      instructions: details.instructions,
    }),
  });
  return mapPrescription(prescription);
}
