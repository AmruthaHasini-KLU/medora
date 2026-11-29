import { apiRequest } from "./apiClient.js";

function idempotencyKey(prefix) {
  if (!globalThis.crypto?.randomUUID) {
    throw new Error("This browser does not support secure payment requests.");
  }
  return `${prefix}-${globalThis.crypto.randomUUID()}`;
}

export const getMyInvoices = () => apiRequest("/api/invoices/me");
export const getMyPayments = () => apiRequest("/api/payments/me");

export const createInvoice = (items) =>
  apiRequest("/api/payments/invoices", {
    method: "POST",
    headers: { "Idempotency-Key": idempotencyKey("invoice") },
    body: JSON.stringify({ items }),
  });

export const createPaymentOrder = (invoiceId) =>
  apiRequest("/api/payments/orders", {
    method: "POST",
    headers: { "Idempotency-Key": idempotencyKey("order") },
    body: JSON.stringify({ invoiceId }),
  });

export const verifyPayment = (details) =>
  apiRequest("/api/payments/verify", {
    method: "POST",
    body: JSON.stringify(details),
  });

export const downloadInvoice = (invoiceId) =>
  apiRequest(`/api/invoices/${invoiceId}/download`, { responseType: "blob" });
