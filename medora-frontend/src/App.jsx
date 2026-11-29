import { Navigate, Route, Routes } from "react-router-dom";
import Footer from "./components/Footer.jsx";
import Navbar from "./components/Navbar.jsx";
import ProtectedRoute from "./components/ProtectedRoute.jsx";
import Appointments from "./pages/Appointments.jsx";
import BookAppointment from "./pages/BookAppointment.jsx";
import DoctorDashboard from "./pages/DoctorDashboard.jsx";
import DoctorProfile from "./pages/DoctorProfile.jsx";
import FindDoctors from "./pages/FindDoctors.jsx";
import ForgotPassword from "./pages/ForgotPassword.jsx";
import Home from "./pages/Home.jsx";
import Laboratory from "./pages/Laboratory.jsx";
import Login from "./pages/Login.jsx";
import OtpVerification from "./pages/OtpVerification.jsx";
import PatientDashboard from "./pages/PatientDashboard.jsx";
import PaymentCenter from "./pages/PaymentCenter.jsx";
import Pharmacy from "./pages/Pharmacy.jsx";
import Prescriptions from "./pages/Prescriptions.jsx";
import Profile from "./pages/Profile.jsx";
import Register from "./pages/Register.jsx";
import ResetPassword from "./pages/ResetPassword.jsx";

function PublicLayout({ children }) {
  return <><Navbar />{children}<Footer /></>;
}

function App() {
  return (
    <Routes>
      <Route path="/" element={<PublicLayout><Home /></PublicLayout>} />
      <Route path="/find-doctors" element={<PublicLayout><FindDoctors /></PublicLayout>} />
      <Route path="/doctors/:id" element={<PublicLayout><DoctorProfile /></PublicLayout>} />
      <Route path="/login" element={<PublicLayout><Login /></PublicLayout>} />
      <Route path="/patient/login" element={<PublicLayout><Login expectedRole="PATIENT" /></PublicLayout>} />
      <Route path="/doctor/login" element={<PublicLayout><Login expectedRole="DOCTOR" /></PublicLayout>} />
      <Route path="/pharmacist/login" element={<PublicLayout><Login expectedRole="PHARMACIST" /></PublicLayout>} />
      <Route path="/laboratory/login" element={<PublicLayout><Login expectedRole="LAB_STAFF" /></PublicLayout>} />
      <Route path="/register" element={<PublicLayout><Register /></PublicLayout>} />
      <Route path="/verify-otp" element={<PublicLayout><OtpVerification /></PublicLayout>} />
      <Route path="/forgot-password" element={<PublicLayout><ForgotPassword /></PublicLayout>} />
      <Route path="/reset-password" element={<PublicLayout><ResetPassword /></PublicLayout>} />
      <Route element={<ProtectedRoute roles={["PATIENT"]} />}>
        <Route path="/book-appointment" element={<PublicLayout><BookAppointment /></PublicLayout>} />
      </Route>
      <Route element={<ProtectedRoute roles={["PATIENT", "DOCTOR"]} />}>
        <Route path="/appointments" element={<Appointments />} />
        <Route path="/prescriptions" element={<Prescriptions />} />
      </Route>
      <Route element={<ProtectedRoute />}>
        <Route path="/profile" element={<Profile />} />
      </Route>
      <Route element={<ProtectedRoute roles={["PATIENT"]} />}>
        <Route path="/medical-records" element={<Profile />} />
      </Route>
      <Route element={<ProtectedRoute roles={["PATIENT"]} />}>
        <Route path="/patient/dashboard" element={<PatientDashboard />} />
        <Route path="/payments" element={<PaymentCenter />} />
      </Route>
      <Route element={<ProtectedRoute roles={["DOCTOR"]} />}>
        <Route path="/doctor/dashboard" element={<DoctorDashboard />} />
      </Route>
      <Route element={<ProtectedRoute roles={["PHARMACIST", "ADMIN"]} />}>
        <Route path="/pharmacy" element={<Pharmacy />} />
      </Route>
      <Route element={<ProtectedRoute roles={["PATIENT", "DOCTOR", "LAB_STAFF", "ADMIN"]} />}>
        <Route path="/laboratory" element={<Laboratory />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default App;
