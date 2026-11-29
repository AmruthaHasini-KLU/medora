const FLOW_KEY = "medora.auth.pending";

export function saveAuthFlow(flow) {
  sessionStorage.setItem(FLOW_KEY, JSON.stringify(flow));
}

export function readAuthFlow() {
  try {
    const stored = sessionStorage.getItem(FLOW_KEY);
    return stored ? JSON.parse(stored) : null;
  } catch {
    sessionStorage.removeItem(FLOW_KEY);
    return null;
  }
}

export function clearAuthFlow() {
  sessionStorage.removeItem(FLOW_KEY);
}
