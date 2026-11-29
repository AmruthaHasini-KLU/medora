const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080";

function readCookie(name) {
  const cookie = document.cookie
    .split("; ")
    .find((entry) => entry.startsWith(`${name}=`));
  return cookie ? decodeURIComponent(cookie.slice(name.length + 1)) : null;
}

export async function apiRequest(path, options = {}) {
  const { responseType, ...requestOptions } = options;
  const method = (requestOptions.method ?? (requestOptions.body ? "POST" : "GET")).toUpperCase();
  const headers = new Headers(requestOptions.headers ?? {});
  const isMultipart = typeof FormData !== "undefined" && requestOptions.body instanceof FormData;
  if (requestOptions.body && !isMultipart && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  const csrfToken = readCookie("MEDORA_CSRF");
  if (csrfToken && !["GET", "HEAD", "OPTIONS"].includes(method)) {
    headers.set("X-CSRF-Token", csrfToken);
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...requestOptions,
    method,
    headers,
    credentials: "include",
  });
  if (!response.ok) {
    const text = await response.text();
    let message = `Medora request failed (${response.status}).`;
    if (text) {
      try {
        const body = JSON.parse(text);
        message = body.message ?? body.detail ?? body.error ?? message;
      } catch {
        message = text;
      }
    }
    const error = new Error(message);
    error.status = response.status;
    throw error;
  }
  if (responseType === "blob") return response.blob();
  if (response.status === 204) return null;
  const text = await response.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}
