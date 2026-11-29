import { apiRequest } from "./apiClient.js";

function mapAppointment(appointment) {
  const appointmentTimeValue = appointment.appointmentTime ?? "";
  const [date = "", time = ""] = appointmentTimeValue.split("T");
  return {
    ...appointment,
    id: appointment.appointmentId,
    doctorId: appointment.practitionerId,
    doctorEmail: appointment.practitionerEmail,
    doctorName: appointment.practitionerEmail ?? "Doctor",
    patientEmail: appointment.patientId,
    patientName: appointment.patientId,
    appointmentTimeValue,
    appointmentDate: date,
    appointmentTime: time.slice(0, 5),
    date,
    time: time.slice(0, 5),
    status: appointment.status === "REQUESTED" ? "PENDING" : appointment.status,
  };
}

export async function getAppointments() {
  const appointments = await apiRequest("/api/appointments/me");
  return appointments.map(mapAppointment);
}

export async function createAppointment(details) {
  const appointmentTime = `${details.appointmentDate}T${details.appointmentTime}:00`;
  const appointment = await apiRequest("/api/appointments", {
    method: "POST",
    body: JSON.stringify({
      patientId: details.patientId,
      practitionerId: String(details.practitionerId),
      appointmentTime,
      reason: details.reason,
    }),
  });
  return mapAppointment(appointment);
}

export async function updateAppointmentStatus(id, status, appointment) {
  const updated = await apiRequest(`/api/appointments/${id}`, {
    method: "PUT",
    body: JSON.stringify({
      appointmentTime: appointment.appointmentTimeValue,
      reason: appointment.reason,
      status,
    }),
  });
  return mapAppointment(updated);
}
