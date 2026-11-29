import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";

function dashboardPath(role) {
  if (role === "DOCTOR") return "/doctor/dashboard";
  if (role === "PHARMACIST" || role === "ADMIN") return "/pharmacy";
  if (role === "LAB_STAFF") return "/laboratory";
  return "/patient/dashboard";
}

export default function ProtectedRoute({ roles }) {
  const { isAuthenticated, isLoading, user } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <main className="loading-panel" role="status">Verifying your secure session...</main>;
  }
  if (!isAuthenticated) return <Navigate to="/login" replace state={{ from: location }} />;
  if (roles && !roles.includes(user.role)) {
    return <Navigate to={dashboardPath(user.role)} replace />;
  }
  return <Outlet />;
}
