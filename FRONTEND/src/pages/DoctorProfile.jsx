import { ArrowLeft, ArrowRight, Award, CalendarCheck, CalendarDays, Clock3, ShieldCheck, Stethoscope } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { getDoctorById } from "../services/doctorService.js";

export default function DoctorProfile() {
  const { id } = useParams();
  const [doctor, setDoctor] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    getDoctorById(id)
      .then((result) => { if (active) setDoctor(result); })
      .catch((requestError) => { if (active) setError(requestError.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [id]);

  if (loading) return <main className="doctor-profile-page"><div className="loading-panel">Loading practitioner profile...</div></main>;

  if (error || !doctor) return <main className="doctor-profile-page"><div className="empty-state"><div className="empty-icon"><Stethoscope size={22} /></div><h3>Doctor profile unavailable</h3><p>{error || "This doctor may no longer be available."}</p><Link className="button button-outline button-small" to="/find-doctors"><ArrowLeft size={15} /> Back to doctors</Link></div></main>;

  const name = doctor.name ?? doctor.fullName ?? "Doctor";
  const specialty = doctor.specialization ?? doctor.specialty ?? "Healthcare professional";
  const initials = doctor.initials ?? name.split(" ").slice(-2).map((part) => part[0]).join("");

  return (
    <main className="doctor-profile-page">
      <div className="doctor-profile-wrap">
        <Link to="/find-doctors" className="back-link"><ArrowLeft size={16} /> Back to doctors</Link>
        <section className="doctor-profile-card panel">
          <div className={`doctor-profile-avatar avatar-${doctor.color ?? "blue"}`}>{initials}</div>
          <div className="doctor-profile-main">
            <p className="eyebrow">{specialty}</p>
            <h1>{name}</h1>
            <p className="profile-qualification">Practitioner details from the MEDORA directory</p>
            <div className="doctor-profile-facts"><span><Award size={16} />{specialty}</span>{doctor.fee != null && <span>Consultation fee: ₹{doctor.fee}</span>}</div>
            {doctor.availability && <div className="profile-availability"><span />{doctor.availability}</div>}
            <div className="doctor-profile-actions"><Link className="button button-primary button-large" to={`/book-appointment?doctor=${encodeURIComponent(doctor.id ?? doctor.doctorId ?? id)}`}>Book an appointment <ArrowRight size={17} /></Link><div className="profile-trust-note"><ShieldCheck size={16} />Appointment details are verified by the service.</div></div>
          </div>
        </section>
        <section className="doctor-profile-details">
          <div className="panel"><span className="profile-detail-icon"><Stethoscope size={18} /></span><h2>Specialty & care</h2><p>{specialty} consultations with appointment requests managed by MEDORA services.</p></div>
          <div className="panel"><span className="profile-detail-icon profile-detail-green"><CalendarCheck size={18} /></span><h2>Appointment information</h2><p>Choose your preferred date and time. Your provider will confirm the request.</p><div className="profile-detail-meta"><span><CalendarDays size={14} />Flexible scheduling</span><span><Clock3 size={14} />Provider confirmation</span></div></div>
        </section>
      </div>
    </main>
  );
}
