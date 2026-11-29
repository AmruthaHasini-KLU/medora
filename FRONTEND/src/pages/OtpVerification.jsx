import { ArrowLeft, ArrowRight, HeartPulse, Mail, ShieldCheck } from "lucide-react";
import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext.jsx";
import { clearAuthFlow, readAuthFlow } from "../services/authFlowStorage.js";
import { logout, resendOtp, verifyOtp } from "../services/authService.js";

function dashboardPath(role) {
  if (role === "DOCTOR") return "/doctor/dashboard";
  if (role === "PHARMACIST" || role === "ADMIN") return "/pharmacy";
  if (role === "LAB_STAFF") return "/laboratory";
  return "/patient/dashboard";
}

export default function OtpVerification() {
  const location = useLocation();
  const navigate = useNavigate();
  const { signIn } = useAuth();
  const flow = location.state?.flow ?? readAuthFlow();
  const [code, setCode] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);

  if (!flow?.challengeId || !["LOGIN", "REGISTRATION"].includes(flow.purpose)) {
    return <Navigate to="/login" replace />;
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    setBusy(true);
    try {
      const result = await verifyOtp(flow.challengeId, code);
      clearAuthFlow();
      if (flow.purpose === "REGISTRATION") {
        setNotice("Your email is verified. Sign in to continue.");
        navigate(flow.role === "DOCTOR" ? "/doctor/login" : "/patient/login", {
          replace: true,
          state: { registrationComplete: true },
        });
        return;
      }

      if (!result.user) throw new Error("The authentication service did not return an account.");
      const expectedRoles = flow.expectedRole === "PHARMACIST"
        ? ["PHARMACIST", "ADMIN"]
        : flow.expectedRole ? [flow.expectedRole] : [];
      if (expectedRoles.length && !expectedRoles.includes(result.user.role)) {
        await logout();
        throw new Error(`This account is registered as a ${result.user.role.toLowerCase()}. Use the matching login instead.`);
      }
      signIn(result.user);
      const requestedPath = flow.returnTo;
      const safeReturnTo = requestedPath?.startsWith("/") && !requestedPath.startsWith("//")
        ? requestedPath
        : dashboardPath(result.user.role);
      navigate(safeReturnTo, { replace: true });
    } catch (verificationError) {
      setError(verificationError.message || "We could not verify that code.");
    } finally {
      setBusy(false);
    }
  }

  async function resend() {
    setError("");
    setNotice("");
    setBusy(true);
    try {
      await resendOtp(flow.challengeId);
      setNotice("A new verification code has been sent if the account is eligible.");
    } catch (resendError) {
      setError(resendError.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-page">
      <div className="auth-aside">
        <div className="auth-aside-content">
          <Link to="/" className="auth-back"><ArrowLeft size={17} /> Back to home</Link>
          <div className="auth-mark"><HeartPulse size={24} /></div>
          <p className="eyebrow">One more step</p>
          <h1>Keep your<br />account secure.</h1>
          <p>Enter the one-time code sent to your email address to continue.</p>
          <div className="auth-aside-card"><span><ShieldCheck size={17} /></span><div><strong>Private by design</strong><small>Your verification code is never stored in your browser.</small></div></div>
        </div>
        <div className="auth-aside-foot">A little more care, every day.</div>
      </div>
      <div className="auth-main">
        <form className="auth-form" onSubmit={submit} noValidate>
          <p className="eyebrow">{flow.purpose === "LOGIN" ? "Email verification" : "Verify your email"}</p>
          <h2>Check your inbox</h2>
          <p className="auth-subtitle">Enter the 6-digit code sent to {flow.email}.</p>
          {error && <div className="alert alert-error" role="alert">{error}</div>}
          {notice && <div className="alert alert-success" role="status">{notice}</div>}
          <label className="field-label" htmlFor="otp-code">Verification code</label>
          <div className="input-wrap"><Mail size={18} /><input id="otp-code" type="text" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength="6" required value={code} onChange={(event) => setCode(event.target.value.replace(/\D/g, "").slice(0, 6))} placeholder="000000" /></div>
          <button className="button button-primary button-full button-large auth-submit" disabled={busy || code.length !== 6}>
            {busy ? "Verifying..." : <>Verify and continue <ArrowRight size={18} /></>}
          </button>
          <button className="button button-outline button-full" type="button" onClick={resend} disabled={busy}>Resend code</button>
          <p className="auth-switch"><Link to="/login">Return to login</Link></p>
        </form>
      </div>
    </main>
  );
}
