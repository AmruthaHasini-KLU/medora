import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { getCurrentUser, logout as endSession } from "../services/authService.js";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [sessionError, setSessionError] = useState("");

  useEffect(() => {
    let active = true;
    getCurrentUser()
      .then((currentUser) => {
        if (active) setUser(currentUser);
      })
      .catch((error) => {
        if (active && error.status !== 401 && error.status !== 403) {
          setSessionError(error.message);
        }
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const signIn = useCallback((nextUser) => {
    setUser(nextUser);
    setSessionError("");
  }, []);

  const logout = useCallback(async () => {
    await endSession();
    setUser(null);
    setSessionError("");
  }, []);

  const value = useMemo(() => ({
    user,
    isLoading,
    sessionError,
    isAuthenticated: Boolean(user),
    signIn,
    logout,
    updateUser: setUser,
  }), [user, isLoading, sessionError, signIn, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider.");
  return context;
}
