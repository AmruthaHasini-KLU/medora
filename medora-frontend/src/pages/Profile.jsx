import { FileHeart, HeartPulse, Save, ShieldCheck, UserRound } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import DashboardLayout from "../components/DashboardLayout.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import { getProfile, updateProfile } from "../services/profileService.js";

export default function Profile() {
  const { user, updateUser } = useAuth();
  const location = useLocation();
  const [form, setForm] = useState({ name: user?.name ?? "", email: user?.email ?? "", phone: user?.phone ?? "" });
  const [warning, setWarning] = useState("");
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [recordsSelected, setRecordsSelected] = useState(false);
  const isDoctor = user?.role === "DOCTOR";

  useEffect(() => {
    let active = true;
    getProfile(user)
      .then((profile) => {
        if (active) setForm({
          name: profile.name ?? "",
          email: profile.email ?? profile.username ?? "",
          phone: profile.phone ?? "",
        });
      })
      .catch((requestError) => { if (active) setWarning(requestError.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [user]);

  useEffect(() => {
    setRecordsSelected(location.pathname === "/medical-records" || location.state?.section === "records");
  }, [location.pathname, location.state]);

  function update(event) {
    setForm({ ...form, [event.target.name]: event.target.value });
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setSuccess("");
    if (!form.name.trim()) return setError("Enter your name.");
    setSaving(true);
    try {
      const updatedProfile = await updateProfile(user, form);
      updateUser(updatedProfile);
      setForm({ name: updatedProfile.name, email: updatedProfile.email, phone: updatedProfile.phone ?? "" });
      setSuccess("Your profile was updated.");
    } catch (requestError) {
      setError(requestError.message || "We could not update your profile.");
    } finally {
      setSaving(false);
    }
  }

  return (
    <DashboardLayout>
      <div className="dashboard-page">
        <div className="dashboard-topline"><span>{isDoctor ? "Doctor workspace" : "Patient workspace"}</span><span className="dashboard-date"><ShieldCheck size={15} /> Your information</span></div>
        <div className="page-title-block"><p className="eyebrow">ACCOUNT SETTINGS</p><h1>{recordsSelected ? "Medical records" : "My profile"}</h1><p>{recordsSelected ? "Review reports and prescriptions shared with your account." : "Manage your name and contact details."}</p></div>
        {!isDoctor && <div className="profile-tabs"><button className={!recordsSelected ? "profile-tab active" : "profile-tab"} onClick={() => setRecordsSelected(false)}><UserRound size={16} /> Profile</button><button className={recordsSelected ? "profile-tab active" : "profile-tab"} onClick={() => setRecordsSelected(true)}><FileHeart size={16} /> Medical records</button></div>}
        {warning && <div className="alert alert-error" role="alert">{warning}</div>}
        {recordsSelected ? (
          <section className="records-empty panel">
            <span className="records-empty-icon"><FileHeart size={25} /></span>
            <h2>Care information</h2>
            <p>Prescriptions are available in your <Link to="/prescriptions">Prescriptions</Link> workspace. Laboratory reports are available from the Laboratory workspace when published by lab staff.</p>
            <div className="records-privacy"><ShieldCheck size={17} /> Records are retrieved from the MEDORA services, not browser storage.</div>
          </section>
        ) : (
          <form className="profile-form panel" onSubmit={submit} noValidate>
            <div className="form-heading"><span className="form-heading-icon"><UserRound size={20} /></span><div><h2>Personal information</h2><p>Your details help your care team know you better.</p></div></div>
            {error && <div className="alert alert-error" role="alert">{error}</div>}{success && <div className="alert alert-success" role="status">{success}</div>}
            <div className="form-two-col">
              <div><label className="field-label" htmlFor="profile-name">Full name</label><input className="text-input" id="profile-name" name="name" value={form.name} onChange={update} disabled={loading || saving} required /></div>
              <div><label className="field-label" htmlFor="profile-email">Email address</label><input className="text-input" id="profile-email" name="email" type="email" value={form.email} disabled readOnly /></div>
            </div>
            <label className="field-label" htmlFor="profile-phone">Phone number</label><input className="text-input" id="profile-phone" name="phone" type="tel" value={form.phone} onChange={update} disabled={loading || saving} />
            <div className="profile-security"><span><HeartPulse size={18} /></span><div><strong>Your information deserves care</strong><p>Email is your verified account identity and cannot be changed here.</p></div></div>
            <button className="button button-primary" disabled={loading || saving}><Save size={17} /> {saving ? "Saving..." : "Save changes"}</button>
          </form>
        )}
      </div>
    </DashboardLayout>
  );
}
