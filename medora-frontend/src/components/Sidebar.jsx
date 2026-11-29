import { Activity, CalendarDays, FileText, FlaskConical, LayoutDashboard, LogOut, Search, UserRound, Users, WalletCards } from "lucide-react";
import { useState } from "react";
import { NavLink, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";

const patientLinks = [
  { to: "/patient/dashboard", label: "Dashboard", icon: LayoutDashboard, end: true },
  { to: "/find-doctors", label: "Find doctors", icon: Search },
  { to: "/appointments", label: "My appointments", icon: CalendarDays },
  { to: "/prescriptions", label: "Prescriptions", icon: FileText },
  { to: "/payments", label: "Payments & invoices", icon: WalletCards },
  { to: "/laboratory", label: "Laboratory", icon: FlaskConical },
  { to: "/medical-records", label: "Medical records", icon: FileText },
  { to: "/profile", label: "My profile", icon: UserRound },
];

const doctorLinks = [
  { to: "/doctor/dashboard", label: "Dashboard", icon: LayoutDashboard, end: true },
  { to: "/profile", label: "My profile", icon: UserRound },
  { to: "/appointments?view=requests", label: "Appointment requests", icon: Users },
  { to: "/appointments", label: "My appointments", icon: CalendarDays },
  { to: "/prescriptions", label: "Prescriptions", icon: FileText },
  { to: "/laboratory", label: "Patient reports", icon: FlaskConical },
];

const pharmacistLinks = [
  { to: "/pharmacy", label: "Pharmacy workspace", icon: LayoutDashboard, end: true },
];
const adminLinks = [
  ...pharmacistLinks,
  { to: "/laboratory", label: "Laboratory workspace", icon: FlaskConical, end: true },
];
const laboratoryLinks = [
  { to: "/laboratory", label: "Laboratory workspace", icon: LayoutDashboard, end: true },
];

export default function Sidebar({ onNavigate }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [logoutError, setLogoutError] = useState("");
  const isDoctor = user?.role === "DOCTOR";
  const isPharmacist = ["PHARMACIST", "ADMIN"].includes(user?.role);
  const isLabStaff = user?.role === "LAB_STAFF";

  async function signOut() {
    setLogoutError("");
    try {
      await logout();
    } catch (error) {
      setLogoutError(error.message);
      return false;
    }
    navigate("/");
    return true;
  }

  return (
    <aside className="dashboard-sidebar">
      <NavLink className="brand sidebar-brand" to="/"><span className="brand-mark"><Activity size={20} /></span><span>medora<span className="brand-period">.</span></span></NavLink>
      <div className="sidebar-label">WORKSPACE</div>
      <nav className="sidebar-nav">
        {(isDoctor ? doctorLinks : user?.role === "ADMIN" ? adminLinks : isPharmacist ? pharmacistLinks : isLabStaff ? laboratoryLinks : patientLinks).map(({ icon: Icon, ...link }) => (
          <NavLink key={link.label} to={link.to} end={link.end} state={link.state} onClick={onNavigate} className={({ isActive }) => `sidebar-link ${isActive ? "sidebar-link-active" : ""}`}>
            <Icon size={18} />{link.label}
          </NavLink>
        ))}
      </nav>
      <div className="sidebar-spacer" />
      {logoutError && <div className="alert alert-error" role="alert">{logoutError}</div>}
      <div className="sidebar-user">
        <div className="user-avatar">{(user?.name ?? user?.fullName ?? "M").slice(0, 1).toUpperCase()}</div>
        <div className="sidebar-user-info"><strong>{user?.name ?? user?.fullName ?? "Medora user"}</strong><span>{isDoctor ? "Doctor account" : user?.role === "ADMIN" ? "Administrator account" : isLabStaff ? "Laboratory account" : isPharmacist ? "Pharmacy account" : "Patient account"}</span></div>
      </div>
      <button className="sidebar-link sidebar-logout" onClick={async () => { if (await signOut()) onNavigate?.(); }}><LogOut size={18} />Log out</button>
    </aside>
  );
}
