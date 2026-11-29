import { apiRequest } from "./apiClient.js";

const ROLES = new Set(["PATIENT", "DOCTOR", "PHARMACIST", "LAB_STAFF", "ADMIN"]);

function mapUser(user) {
  if (!user?.username || !ROLES.has(user.role)) {
    throw new Error("The authentication service returned an unsupported account.");
  }
  return {
    id: user.id ?? user.username,
    username: user.username,
    email: user.username,
    name: user.name ?? user.username,
    phone: user.phone ?? "",
    role: user.role,
  };
}

export async function login({ email, password }) {
  return apiRequest("/auth/login", {
    method: "POST",
    body: JSON.stringify({ username: email.trim().toLowerCase(), password }),
  });
}

export async function register(details) {
  return apiRequest("/auth/register", {
    method: "POST",
    body: JSON.stringify({
      username: details.email.trim().toLowerCase(),
      password: details.password,
      name: details.name.trim(),
      phone: details.phone?.trim() ?? "",
      role: details.role,
    }),
  });
}

export async function verifyOtp(challengeId, code) {
  const response = await apiRequest("/auth/otp/verify", {
    method: "POST",
    body: JSON.stringify({ challengeId, code }),
  });
  return { ...response, user: response.user ? mapUser(response.user) : null };
}

export async function resendOtp(challengeId) {
  return apiRequest("/auth/otp/resend", {
    method: "POST",
    body: JSON.stringify({ challengeId }),
  });
}

export async function requestPasswordReset(username) {
  return apiRequest("/auth/password-reset/request", {
    method: "POST",
    body: JSON.stringify({ username: username.trim().toLowerCase() }),
  });
}

export async function resetPassword({ challengeId, code, newPassword }) {
  return apiRequest("/auth/password-reset", {
    method: "POST",
    body: JSON.stringify({ challengeId, code, newPassword }),
  });
}

export async function getCurrentUser() {
  return mapUser(await apiRequest("/auth/me"));
}

export async function updateCurrentUser(details) {
  return mapUser(await apiRequest("/auth/me", {
    method: "PUT",
    body: JSON.stringify({ name: details.name, phone: details.phone }),
  }));
}

export function logout() {
  return apiRequest("/auth/logout", { method: "POST" });
}
