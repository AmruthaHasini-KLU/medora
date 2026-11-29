import { apiRequest } from "./apiClient.js";

function mapDoctor(doctor) {
  return {
    ...doctor,
    id: doctor.practitionerId,
    doctorId: doctor.practitionerId,
    fee: doctor.consultationFee,
    availability: doctor.availabilityStatus,
  };
}

export async function getDoctors() {
  const doctors = await apiRequest("/api/practitioners/directory");
  return doctors.map(mapDoctor);
}

export async function getDoctorById(id) {
  const doctor = await apiRequest(`/api/practitioners/directory/${encodeURIComponent(id)}`);
  return mapDoctor(doctor);
}
