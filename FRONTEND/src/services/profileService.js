import { getCurrentUser, updateCurrentUser } from "./authService.js";

export async function getProfile() {
  return getCurrentUser();
}

export async function updateProfile(_user, details) {
  return updateCurrentUser(details);
}
