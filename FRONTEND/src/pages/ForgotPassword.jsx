import { ArrowLeft, ArrowRight, HeartPulse, Mail } from "lucide-react";
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { saveAuthFlow } from "../services/authFlowStorage.js";
import { requestPasswordReset } from "../services/authService.js";

export default function ForgotPassword() {
  const [email, setEmail] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const navigate = useNavigate();

  async function submit(event) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      const challenge = await requestPasswordReset(email);
      const flow = { purpose: "PASSWORD_RESET", challengeId: challenge.challengeId, email: email.trim().toLowerCase() };
      saveAuthFlow(flow);
      navigate("/reset-password", { state: { flow } });
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-page">
      <div className="auth-aside"><div className="auth-aside-content"><Link to="/login" className="auth-back"><ArrowLeft size={17} /> Back to login</Link><div className="auth-mark"><HeartPulse size={24} /></div><p className="eyebrow">Account recovery</p><h1>A fresh start<br />is one step away.</h1><p>We will email a one-time code if an account matches the address you provide.</p></div><div className="auth-aside-foot">A little more care, every day.</div></div>
      <div className="auth-main"><form className="auth-form" onSubmit={submit} noValidate>
        <p className="eyebrow">PASSWORD RESET</p><h2>Forgot your password?</h2><p className="auth-subtitle">Enter your account email to request a verification code.</p>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        <label className="field-label" htmlFor="reset-email">Email address</label><div className="input-wrap"><Mail size={18} /><input id="reset-email" type="email" autoComplete="email" required value={email} onChange={(event) => setEmail(event.target.value)} placeholder="you@example.com" /></div>
        <button className="button button-primary button-full button-large auth-submit" disabled={busy}>{busy ? "Sending..." : <>Send verification code <ArrowRight size={18} /></>}</button>
        <p className="auth-legal">For privacy, the response is the same whether or not the email is associated with an account.</p>
      </form></div>
    </main>
  );
}
