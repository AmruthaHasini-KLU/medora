import { ArrowLeft, CalendarDays, CheckCircle2, Clock3, FileText, Stethoscope } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { createAppointment } from "../services/appointmentService.js";
import { getDoctors } from "../services/doctorService.js";
import { useAuth } from "../context/AuthContext.jsx";

function localDateString(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export default function BookAppointment() {
  const [searchParams] = useSearchParams();
  const { user } = useAuth();
  const [doctors, setDoctors] = useState([]);
  const [loadingDoctors, setLoadingDoctors] = useState(true);
  const [form, setForm] = useState({ doctorId: searchParams.get("doctor") ?? "", appointmentDate: "", appointmentTime: "", reason: "" });
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let active = true;
    getDoctors()
      .then((result) => { if (active) setDoctors(result); })
      .catch((requestError) => { if (active) setError(requestError.message); })
      .finally(() => { if (active) setLoadingDoctors(false); });
    return () => { active = false; };
  }, []);

  function update(event) {
    setForm({ ...form, [event.target.name]: event.target.value });
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setSuccess("");
    if (!form.doctorId || !form.appointmentDate || !form.appointmentTime || !form.reason.trim()) {
      return setError("Complete each field before requesting your appointment.");
    }
    if (form.appointmentDate < localDateString(new Date())) return setError("Choose today or a future date.");
    setBusy(true);
    try {
      const doctor = doctors.find((item) => String(item.id ?? item.doctorId) === form.doctorId);
      if (!doctor) return setError("Choose a doctor from the list.");
      await createAppointment({
        patientId: user.email,
        practitionerId: doctor.id ?? doctor.doctorId,
        appointmentDate: form.appointmentDate,
        appointmentTime: form.appointmentTime,
        reason: form.reason.trim(),
      });
      setSuccess("Appointment request sent. Its status is pending until the provider responds.");
      setForm({ ...form, appointmentDate: "", appointmentTime: "", reason: "" });
    } catch (requestError) {
      setError(requestError.message || "We could not save your appointment request.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="booking-page">
      <div className="booking-layout">
        <div className="booking-intro"><Link to="/find-doctors" className="back-link"><ArrowLeft size={16} /> Back to doctors</Link><p className="eyebrow"><CalendarDays size={15} /> Take the next step</p><h1>Book an<br /><span>appointment.</span></h1><p>Choose a doctor and a time that works for you. Your provider will confirm the request.</p><div className="booking-note"><span><CheckCircle2 size={18} /></span><div><strong>It starts with a request</strong><p>Your appointment is confirmed after your doctor approves it.</p></div></div></div>
        <form className="booking-form panel" onSubmit={submit} noValidate>
          <div className="form-heading"><span className="form-heading-icon"><Stethoscope size={20} /></span><div><h2>Appointment details</h2><p>Tell us what works best for you.</p></div></div>
          {error && <div className="alert alert-error" role="alert">{error}</div>}
          {success && <div className="alert alert-success" role="status">{success}</div>}
          <label className="field-label" htmlFor="doctorId">Choose a doctor</label><select className="select-input" id="doctorId" name="doctorId" value={form.doctorId} onChange={update} disabled={loadingDoctors}><option value="">{loadingDoctors ? "Loading doctors..." : "Select a doctor"}</option>{doctors.map((doctor, index) => { const id = doctor.id ?? doctor.doctorId ?? ""; return <option key={id || index} value={id}>{doctor.name ?? doctor.fullName ?? "Doctor"} — {doctor.specialization ?? doctor.specialty ?? "Specialist"}</option>; })}</select>
          {!loadingDoctors && !doctors.length && <div className="alert alert-info" role="status">No providers are currently available to book.</div>}
          <div className="form-two-col"><div><label className="field-label" htmlFor="appointmentDate">Preferred date</label><div className="input-wrap"><CalendarDays size={18} /><input id="appointmentDate" name="appointmentDate" type="date" min={localDateString(new Date())} value={form.appointmentDate} onChange={update} /></div></div><div><label className="field-label" htmlFor="appointmentTime">Preferred time</label><div className="input-wrap"><Clock3 size={18} /><input id="appointmentTime" name="appointmentTime" type="time" value={form.appointmentTime} onChange={update} /></div></div></div>
          <label className="field-label" htmlFor="reason">Reason for consultation</label><div className="textarea-wrap"><FileText size={18} /><textarea id="reason" name="reason" rows="4" placeholder="Share a little about what you'd like to discuss..." value={form.reason} onChange={update} maxLength="500" /></div>
          <p className="form-hint">Please don't include highly sensitive personal information.</p>
          <button className="button button-primary button-full button-large" disabled={busy || loadingDoctors || !doctors.length}>{busy ? "Sending request..." : <>Request appointment <CalendarDays size={18} /></>}</button>
        </form>
      </div>
    </main>
  );
}
