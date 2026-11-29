import { apiRequest } from "./apiClient.js";

const BASE = "/api/laboratory";

export const getLaboratories = () => apiRequest(`${BASE}/labs`);
export const getLabTests = () => apiRequest(`${BASE}/tests`);
export const getAllLabTests = () => apiRequest(`${BASE}/tests/manage`);
export const getMyLabBookings = () => apiRequest(`${BASE}/bookings/me`);
export const getLabBookings = () => apiRequest(`${BASE}/bookings`);
export const getMyLabReports = () => apiRequest(`${BASE}/patients/me/reports`);
export const getPatientLabReports = (username) =>
  apiRequest(`${BASE}/patients/${encodeURIComponent(username)}/reports`);

export const createLaboratory = (laboratory) =>
  apiRequest(`${BASE}/labs`, { method: "POST", body: JSON.stringify(laboratory) });
export const createLabTest = (test) =>
  apiRequest(`${BASE}/tests`, { method: "POST", body: JSON.stringify(test) });
export const updateLabTest = (testId, test) =>
  apiRequest(`${BASE}/tests/${testId}`, { method: "PUT", body: JSON.stringify(test) });
export const createLabBooking = (booking) =>
  apiRequest(`${BASE}/bookings`, { method: "POST", body: JSON.stringify(booking) });
export const updateLabBookingStatus = (bookingId, status) =>
  apiRequest(`${BASE}/bookings/${bookingId}/status`, {
    method: "PUT",
    body: JSON.stringify({ status }),
  });
export const uploadLabReport = (bookingId, file, summary) => {
  const formData = new FormData();
  formData.append("file", file);
  if (summary) formData.append("summary", summary);
  return apiRequest(`${BASE}/bookings/${bookingId}/reports`, {
    method: "POST",
    body: formData,
  });
};
export const downloadLabReport = (reportId) =>
  apiRequest(`${BASE}/reports/${reportId}`, { responseType: "blob" });
