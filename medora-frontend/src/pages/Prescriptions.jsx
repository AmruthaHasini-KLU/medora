import { ClipboardPlus, FileText, Pill, Printer, Save } from "lucide-react";
import { useCallback, useState } from "react";
import DashboardLayout from "../components/DashboardLayout.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import useResource from "../hooks/useResource.js";
import { getAppointments } from "../services/appointmentService.js";
import { createPrescription, getPrescriptions } from "../services/prescriptionService.js";

const initialForm = {
  appointmentId: "",
  diagnosis: "",
  medicine: "",
  dosage: "",
  frequency: "",
  duration: "",
  instructions: "",
};

function PrescriptionCard({ prescription }) {
  return (
    <article className="prescription-card">
      <div className="prescription-card-head"><span className="prescription-icon"><FileText size={19} /></span><div><p className="eyebrow">{prescription.date ? new Date(prescription.date).toLocaleDateString() : "Date not provided"}</p><h3>Prescription #{prescription.id}</h3></div><button className="icon-button print-button" onClick={() => window.print()} aria-label="Print prescription"><Printer size={17} /></button></div>
      <div className="prescription-details"><p><span>Patient</span><strong>{prescription.patientId ?? prescription.patientEmail}</strong></p><p><span>Prescribed by</span><strong>{prescription.doctorId ?? prescription.doctorEmail}</strong></p></div>
      <div className="medicine-row"><span className="medicine-icon"><Pill size={18} /></span><div><strong>Medication details</strong><span className="prescription-medication-details">{prescription.medicine}</span></div></div>
      {prescription.instructions && <div className="prescription-instructions"><strong>Instructions</strong><p>{prescription.instructions}</p></div>}
    </article>
  );
}

export default function Prescriptions() {
  const { user } = useAuth();
  const isDoctor = user?.role === "DOCTOR";
  const [form, setForm] = useState(initialForm);
  const [formError, setFormError] = useState("");
  const [success, setSuccess] = useState("");
  const [saving, setSaving] = useState(false);
  const loadPrescriptions = useCallback(() => getPrescriptions(), []);
  const loadAppointments = useCallback(() => isDoctor ? getAppointments() : Promise.resolve([]), [isDoctor]);
  const { data: prescriptions, loading, warning, setData } = useResource(loadPrescriptions);
  const { data: appointments, warning: appointmentWarning } = useResource(loadAppointments);

  function update(event) {
    setForm({ ...form, [event.target.name]: event.target.value });
  }

  async function submit(event) {
    event.preventDefault();
    setFormError("");
    setSuccess("");
    if (Object.entries(form).some(([key, value]) => key !== "instructions" && !String(value).trim())) {
      return setFormError("Complete the appointment, diagnosis, medication, dosage, frequency, and duration fields.");
    }

    setSaving(true);
    try {
      const medicationDetails = [
        `Diagnosis: ${form.diagnosis.trim()}`,
        `Medicine: ${form.medicine.trim()}`,
        `Dosage: ${form.dosage.trim()}`,
        `Frequency: ${form.frequency.trim()}`,
        `Duration: ${form.duration.trim()}`,
      ].join("\n");
      const created = await createPrescription({
        appointmentId: form.appointmentId,
        medicationDetails,
        instructions: form.instructions.trim(),
      });
      setSuccess("Prescription saved for the selected appointment.");
      setForm(initialForm);
      setData((current) => [created, ...current]);
    } catch (error) {
      setFormError(error.message || "Could not save this prescription.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <DashboardLayout>
      <div className="dashboard-page">
        <div className="dashboard-topline"><span>{isDoctor ? "Doctor workspace" : "Patient workspace"}</span><span className="dashboard-date"><FileText size={15} /> Clear, connected care</span></div>
        <div className="page-title-block"><p className="eyebrow">{isDoctor ? "PATIENT CARE" : "YOUR CARE"}</p><h1>{isDoctor ? "Prescriptions" : "My prescriptions"}</h1><p>{isDoctor ? "Create a treatment plan attached to an appointment you are authorized to manage." : "Review prescriptions shared by your care team."}</p></div>
        {warning && <div className="alert alert-error" role="alert">{warning}</div>}
        {appointmentWarning && isDoctor && <div className="alert alert-error" role="alert">{appointmentWarning}</div>}
        {isDoctor && <form className="prescription-form panel" onSubmit={submit} noValidate>
          <div className="form-heading"><span className="form-heading-icon"><ClipboardPlus size={20} /></span><div><h2>Write a prescription</h2><p>The server verifies your appointment access and supplies the patient identity.</p></div></div>
          {formError && <div className="alert alert-error" role="alert">{formError}</div>}{success && <div className="alert alert-success" role="status">{success}</div>}
          <label className="field-label" htmlFor="appointmentId">Appointment</label>
          <select className="select-input" id="appointmentId" name="appointmentId" required value={form.appointmentId} onChange={update}>
            <option value="">Select an appointment</option>
            {appointments.map((appointment) => <option key={appointment.appointmentId} value={appointment.appointmentId}>#{appointment.appointmentId} · {appointment.patientId} · {appointment.date} {appointment.time}</option>)}
          </select>
          <div className="form-two-col"><div><label className="field-label" htmlFor="diagnosis">Diagnosis</label><input className="text-input" id="diagnosis" name="diagnosis" value={form.diagnosis} onChange={update} /></div><div><label className="field-label" htmlFor="medicine">Medicine name</label><input className="text-input" id="medicine" name="medicine" value={form.medicine} onChange={update} /></div></div>
          <div className="form-three-col"><div><label className="field-label" htmlFor="dosage">Dosage</label><input className="text-input" id="dosage" name="dosage" value={form.dosage} onChange={update} /></div><div><label className="field-label" htmlFor="frequency">Frequency</label><input className="text-input" id="frequency" name="frequency" value={form.frequency} onChange={update} /></div><div><label className="field-label" htmlFor="duration">Duration</label><input className="text-input" id="duration" name="duration" value={form.duration} onChange={update} /></div></div>
          <label className="field-label" htmlFor="instructions">Instructions</label><textarea className="plain-textarea" id="instructions" name="instructions" rows="3" value={form.instructions} onChange={update} />
          <button className="button button-primary" disabled={saving || !appointments.length}><Save size={17} /> {saving ? "Saving..." : "Save prescription"}</button>
        </form>}
        <section className="prescription-list-section"><div className="section-title-row"><div><p className="eyebrow">{isDoctor ? "RECENTLY CREATED" : "YOUR TREATMENT"}</p><h2>{isDoctor ? "Recent prescriptions" : "Available prescriptions"}</h2></div><span className="directory-result">{prescriptions.length} total</span></div>
          {loading ? <div className="loading-panel"><span className="spinner" /> Loading prescriptions...</div> : prescriptions.length ? <div className="prescription-grid">{prescriptions.map((prescription) => <PrescriptionCard prescription={prescription} key={prescription.id} />)}</div> : <div className="empty-state"><div className="empty-icon"><FileText size={23} /></div><h3>No prescriptions yet</h3><p>Prescriptions shared with your account will appear here.</p></div>}
        </section>
      </div>
    </DashboardLayout>
  );
}
