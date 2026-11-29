import { ArrowLeft, ArrowRight, HeartPulse, LockKeyhole } from "lucide-react";
import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { clearAuthFlow, readAuthFlow, saveAuthFlow } from "../services/authFlowStorage.js";
import { resendOtp, resetPassword } from "../services/authService.js";

export default function ResetPassword() {
  const location = useLocation();
  const navigate = useNavigate();
  const flow = location.state?.flow ?? readAuthFlow();
  const [form, setForm] = useState({ code: "", newPassword: "", confirmPassword: "" });
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);

  if (!flow?.challengeId || flow.purpose !== "PASSWORD_RESET") {
    return <Navigate to="/forgot-password" replace />;
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    if (form.newPassword.length < 8) return setError("Choose a password with at least 8 characters.");
    if (form.newPassword !== form.confirmPassword) return setError("Your passwords do not match.");
    setBusy(true);
    try {
      await resetPassword({ challengeId: flow.challengeId, code: form.code, newPassword: form.newPassword });
      clearAuthFlow();
      navigate("/login", { replace: true, state: { passwordResetComplete: true } });
    } catch (resetError) {
      setError(resetError.message);
    } finally {
      setBusy(false);
    }
  }

  async function resend() {
    setError("");
    setNotice("");
    setBusy(true);
    try {
      const challenge = await resendOtp(flow.challengeId);
      const nextFlow = { ...flow, expiresAt: challenge.expiresAt };
      saveAuthFlow(nextFlow);
      setNotice("A new verification code has been sent if the account is eligible.");
    } catch (resendError) {
      setError(resendError.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-page">
      <div className="auth-aside"><div className="auth-aside-content"><Link to="/login" className="auth-back"><ArrowLeft size={17} /> Back to login</Link><div className="auth-mark"><HeartPulse size={24} /></div><p className="eyebrow">Secure reset</p><h1>Choose a new<br />password.</h1><p>Use the emailed code to confirm your identity before changing your password.</p></div><div className="auth-aside-foot">A little more care, every day.</div></div>
      <div className="auth-main"><form className="auth-form" onSubmit={submit} noValidate>
        <p className="eyebrow">PASSWORD RESET</p><h2>Set a new password</h2><p className="auth-subtitle">Enter the code sent to {flow.email} and choose a new password.</p>
        {error && <div className="alert alert-error" role="alert">{error}</div>}{notice && <div className="alert alert-success" role="status">{notice}</div>}
        <label className="field-label" htmlFor="reset-code">Verification code</label><input className="text-input" id="reset-code" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength="6" required value={form.code} onChange={(event) => setForm({ ...form, code: event.target.value.replace(/\D/g, "").slice(0, 6) })} />
        <label className="field-label" htmlFor="new-password">New password</label><div className="input-wrap"><LockKeyhole size={18} /><input id="new-password" type="password" autoComplete="new-password" minLength="8" maxLength="72" required value={form.newPassword} onChange={(event) => setForm({ ...form, newPassword: event.target.value })} /></div>
        <label className="field-label" htmlFor="confirm-new-password">Confirm new password</label><div className="input-wrap"><LockKeyhole size={18} /><input id="confirm-new-password" type="password" autoComplete="new-password" required value={form.confirmPassword} onChange={(event) => setForm({ ...form, confirmPassword: event.target.value })} /></div>
        <button className="button button-primary button-full button-large auth-submit" disabled={busy}>{busy ? "Updating..." : <>Update password <ArrowRight size={18} /></>}</button>
        <button className="button button-outline button-full" type="button" onClick={resend} disabled={busy}>Resend code</button>
      </form></div>
    </main>
  );
}
