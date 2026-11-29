import { Activity, FileText, FlaskConical, Home, Microscope, Plus, RefreshCw, Upload } from "lucide-react";
import { useCallback, useEffect, useState } from "react";
import DashboardLayout from "../components/DashboardLayout.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import {
  createLabBooking,
  createLabTest,
  createLaboratory,
  downloadLabReport,
  getAllLabTests,
  getLabBookings,
  getLaboratories,
  getLabTests,
  getMyLabBookings,
  getMyLabReports,
  getPatientLabReports,
  updateLabBookingStatus,
  updateLabTest,
  uploadLabReport,
} from "../services/laboratoryService.js";

const initialTest = {
  labId: "",
  testCode: "",
  testName: "",
  description: "",
  price: "",
  sampleType: "",
  homeCollectionAvailable: false,
  turnaroundHours: "24",
  available: true,
};

const initialLab = { labName: "", address: "", phone: "", email: "", active: true };

function nextStatuses(status) {
  if (status === "BOOKED") return ["SAMPLE_COLLECTED", "CANCELLED"];
  if (status === "SAMPLE_COLLECTED") return ["IN_PROCESS", "CANCELLED"];
  return [];
}

function formatDate(value) {
  return value ? new Date(value).toLocaleString() : "Not scheduled";
}

export default function Laboratory() {
  const { user } = useAuth();
  const isPatient = user?.role === "PATIENT";
  const isDoctor = user?.role === "DOCTOR";
  const canManage = ["LAB_STAFF", "ADMIN"].includes(user?.role);
  const [labs, setLabs] = useState([]);
  const [tests, setTests] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [reports, setReports] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [testForm, setTestForm] = useState(initialTest);
  const [editingTestId, setEditingTestId] = useState(null);
  const [labForm, setLabForm] = useState(initialLab);
  const [bookingForm, setBookingForm] = useState({
    testId: "",
    homeCollection: false,
    collectionAddress: "",
    preferredCollectionAt: "",
    appointmentId: "",
  });
  const [doctorPatient, setDoctorPatient] = useState("");
  const [doctorReports, setDoctorReports] = useState([]);
  const [uploads, setUploads] = useState({});

  const refresh = useCallback(async () => {
    setError("");
    setLoading(true);
    try {
      const [nextLabs, nextTests] = await Promise.all([
        getLaboratories(),
        canManage ? getAllLabTests() : getLabTests(),
      ]);
      setLabs(nextLabs);
      setTests(nextTests);
      if (isPatient) {
        const [nextBookings, nextReports] = await Promise.all([getMyLabBookings(), getMyLabReports()]);
        setBookings(nextBookings);
        setReports(nextReports);
      } else if (canManage) {
        setBookings(await getLabBookings());
      }
    } catch (requestError) {
      setError(requestError.message || "Could not load laboratory information.");
    } finally {
      setLoading(false);
    }
  }, [canManage, isPatient]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  function updateBookingForm(event) {
    const { name, value, type, checked } = event.target;
    setBookingForm((current) => ({ ...current, [name]: type === "checkbox" ? checked : value }));
  }

  async function bookTest(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    setBusy(true);
    try {
      await createLabBooking({
        testId: Number(bookingForm.testId),
        homeCollection: bookingForm.homeCollection,
        collectionAddress: bookingForm.homeCollection ? bookingForm.collectionAddress : null,
        preferredCollectionAt: bookingForm.homeCollection ? bookingForm.preferredCollectionAt : null,
        appointmentId: bookingForm.appointmentId ? Number(bookingForm.appointmentId) : null,
      });
      setBookingForm({ testId: "", homeCollection: false, collectionAddress: "", preferredCollectionAt: "", appointmentId: "" });
      setNotice("Your laboratory booking is confirmed. Use its tracking code to follow sample progress.");
      await refresh();
    } catch (requestError) {
      setError(requestError.message || "Could not book this laboratory test.");
    } finally {
      setBusy(false);
    }
  }

  function editTest(test) {
    setEditingTestId(test.testId);
    setTestForm({
      labId: String(test.labId),
      testCode: test.testCode,
      testName: test.testName,
      description: test.description ?? "",
      price: String(test.price),
      sampleType: test.sampleType,
      homeCollectionAvailable: test.homeCollectionAvailable,
      turnaroundHours: String(test.turnaroundHours),
      available: test.available,
    });
  }

  async function saveTest(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    setBusy(true);
    const payload = {
      ...testForm,
      labId: Number(testForm.labId),
      price: Number(testForm.price),
      turnaroundHours: Number(testForm.turnaroundHours),
    };
    try {
      if (editingTestId) await updateLabTest(editingTestId, payload);
      else await createLabTest(payload);
      setTestForm(initialTest);
      setEditingTestId(null);
      setNotice(editingTestId ? "Laboratory test updated." : "Laboratory test added.");
      await refresh();
    } catch (requestError) {
      setError(requestError.message || "Could not save this laboratory test.");
    } finally {
      setBusy(false);
    }
  }

  async function saveLab(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    setBusy(true);
    try {
      await createLaboratory(labForm);
      setLabForm(initialLab);
      setNotice("Laboratory registered.");
      await refresh();
    } catch (requestError) {
      setError(requestError.message || "Could not register this laboratory.");
    } finally {
      setBusy(false);
    }
  }

  async function moveBooking(bookingId, status) {
    setError("");
    setNotice("");
    setBusy(true);
    try {
      await updateLabBookingStatus(bookingId, status);
      setNotice(`Booking #${bookingId} updated to ${status.toLowerCase().replaceAll("_", " ")}.`);
      await refresh();
    } catch (requestError) {
      setError(requestError.message || "Could not update booking status.");
    } finally {
      setBusy(false);
    }
  }

  async function submitReport(bookingId) {
    const upload = uploads[bookingId] ?? {};
    if (!upload.file) {
      setError("Choose a PDF, JPEG, or PNG report file first.");
      return;
    }
    setError("");
    setNotice("");
    setBusy(true);
    try {
      await uploadLabReport(bookingId, upload.file, upload.summary ?? "");
      setUploads((current) => ({ ...current, [bookingId]: { file: null, summary: "" } }));
      setNotice(`Report uploaded for booking #${bookingId}.`);
      await refresh();
    } catch (requestError) {
      setError(requestError.message || "Could not upload this report.");
    } finally {
      setBusy(false);
    }
  }

  async function searchDoctorReports(event) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      setDoctorReports(await getPatientLabReports(doctorPatient.trim()));
    } catch (requestError) {
      setError(requestError.message || "Could not load this patient's reports.");
    } finally {
      setBusy(false);
    }
  }

  async function downloadReport(report) {
    setError("");
    try {
      const blob = await downloadLabReport(report.reportId);
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = report.fileName || `lab-report-${report.reportId}`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (requestError) {
      setError(requestError.message || "Could not download this report.");
    }
  }

  const title = canManage ? "Laboratory operations" : isDoctor ? "Patient laboratory reports" : "Laboratory care";

  return (
    <DashboardLayout>
      <div className="dashboard-page">
        <div className="dashboard-topline"><span>{canManage ? "Lab workspace" : isDoctor ? "Doctor workspace" : "Patient workspace"}</span><span className="dashboard-date"><Activity size={15} /> Verified laboratory services</span></div>
        <div className="page-title-block"><p className="eyebrow">LABORATORY SERVICES</p><h1>{title}</h1><p>{canManage ? "Manage the catalogue, sample workflow and clinical report uploads." : isDoctor ? "Find reports only for patients connected to your authorized appointments." : "Browse test prices, arrange sample collection and follow your results."}</p></div>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        {notice && <div className="alert alert-success" role="status">{notice}</div>}
        <div className="section-title-row"><div><p className="eyebrow">TEST CATALOGUE</p><h2>Available laboratory tests</h2></div><button className="button button-outline button-small" onClick={refresh} disabled={loading}><RefreshCw size={15} /> Refresh</button></div>
        {loading ? <div className="loading-panel"><span className="spinner" /> Loading laboratory catalogue...</div> : tests.length ? <div className="doctor-grid">
          {tests.map((test) => <article className="doctor-card panel" key={test.testId}>
            <div className="doctor-card-top"><span className="doctor-avatar"><Microscope size={22} /></span><span className={`status-pill ${test.available ? "status-confirmed" : "status-cancelled"}`}>{test.available ? "Available" : "Unavailable"}</span></div>
            <h3>{test.testName}</h3><p className="doctor-specialty">{test.labName} · {test.sampleType}</p>
            <div className="appointment-card-meta"><span><FlaskConical size={14} /> {test.turnaroundHours} hour turnaround</span><strong>₹{Number(test.price).toFixed(2)}</strong></div>
            {test.description && <p>{test.description}</p>}
            {canManage && <button className="button button-outline button-small" onClick={() => editTest(test)}>Edit test</button>}
            {test.homeCollectionAvailable && <p className="profile-trust-note"><Home size={14} /> Home collection available</p>}
          </article>)}
        </div> : <div className="empty-state"><div className="empty-icon"><FlaskConical size={22} /></div><h3>No tests available</h3><p>Tests added by laboratory staff will appear here.</p></div>}

        {isPatient && <section className="panel pharmacy-panel">
          <div className="form-heading"><span className="form-heading-icon"><CalendarDays size={20} /></span><div><h2>Book a laboratory test</h2><p>The server verifies availability and records the price at booking.</p></div></div>
          <form onSubmit={bookTest} className="profile-form">
            <label className="field-label" htmlFor="lab-test-id">Test</label>
            <select className="select-input" id="lab-test-id" name="testId" value={bookingForm.testId} onChange={updateBookingForm} required>
              <option value="">Choose a test</option>
              {tests.filter((test) => test.available).map((test) => <option value={test.testId} key={test.testId}>{test.testName} · ₹{Number(test.price).toFixed(2)} · {test.labName}</option>)}
            </select>
            <label className="field-label"><input type="checkbox" name="homeCollection" checked={bookingForm.homeCollection} onChange={updateBookingForm} /> Request home collection</label>
            {bookingForm.homeCollection && <>
              <label className="field-label" htmlFor="collection-address">Collection address</label><textarea className="plain-textarea" id="collection-address" name="collectionAddress" rows="2" value={bookingForm.collectionAddress} onChange={updateBookingForm} required />
              <label className="field-label" htmlFor="collection-time">Preferred collection time</label><input className="text-input" id="collection-time" type="datetime-local" name="preferredCollectionAt" value={bookingForm.preferredCollectionAt} onChange={updateBookingForm} required />
            </>}
            <label className="field-label" htmlFor="lab-appointment-id">Appointment ID (optional)</label><input className="text-input" id="lab-appointment-id" type="number" min="1" name="appointmentId" value={bookingForm.appointmentId} onChange={updateBookingForm} />
            <button className="button button-primary" disabled={busy || loading || !tests.some((test) => test.available)}><Plus size={16} /> {busy ? "Booking..." : "Book test"}</button>
          </form>
        </section>}

        {canManage && <div className="form-two-col laboratory-management">
          {user.role === "ADMIN" && <form className="panel profile-form" onSubmit={saveLab}>
            <div className="form-heading"><span className="form-heading-icon"><Home size={20} /></span><div><h2>Register a laboratory</h2><p>Laboratories own their test catalogues and prices.</p></div></div>
            <label className="field-label" htmlFor="lab-name">Laboratory name</label><input className="text-input" id="lab-name" value={labForm.labName} onChange={(event) => setLabForm({ ...labForm, labName: event.target.value })} required />
            <label className="field-label" htmlFor="lab-address">Address</label><textarea className="plain-textarea" id="lab-address" rows="2" value={labForm.address} onChange={(event) => setLabForm({ ...labForm, address: event.target.value })} required />
            <div className="form-two-col"><div><label className="field-label" htmlFor="lab-phone">Phone</label><input className="text-input" id="lab-phone" value={labForm.phone} onChange={(event) => setLabForm({ ...labForm, phone: event.target.value })} /></div><div><label className="field-label" htmlFor="lab-email">Email</label><input className="text-input" id="lab-email" type="email" value={labForm.email} onChange={(event) => setLabForm({ ...labForm, email: event.target.value })} /></div></div>
            <button className="button button-primary" disabled={busy}><Plus size={16} /> Register laboratory</button>
          </form>}
          <form className="panel profile-form" onSubmit={saveTest}>
            <div className="form-heading"><span className="form-heading-icon"><FlaskConical size={20} /></span><div><h2>{editingTestId ? "Update a test" : "Add a test"}</h2><p>Set the price and availability in the Laboratory service.</p></div></div>
            <label className="field-label" htmlFor="test-lab">Laboratory</label><select className="select-input" id="test-lab" value={testForm.labId} onChange={(event) => setTestForm({ ...testForm, labId: event.target.value })} required><option value="">Choose a laboratory</option>{labs.filter((lab) => lab.active).map((lab) => <option key={lab.labId} value={lab.labId}>{lab.labName}</option>)}</select>
            <div className="form-two-col"><div><label className="field-label" htmlFor="test-code">Test code</label><input className="text-input" id="test-code" value={testForm.testCode} onChange={(event) => setTestForm({ ...testForm, testCode: event.target.value })} required /></div><div><label className="field-label" htmlFor="test-name">Test name</label><input className="text-input" id="test-name" value={testForm.testName} onChange={(event) => setTestForm({ ...testForm, testName: event.target.value })} required /></div></div>
            <label className="field-label" htmlFor="test-description">Description</label><textarea className="plain-textarea" id="test-description" rows="2" value={testForm.description} onChange={(event) => setTestForm({ ...testForm, description: event.target.value })} />
            <div className="form-three-col"><div><label className="field-label" htmlFor="test-price">Price (₹)</label><input className="text-input" id="test-price" type="number" min="0" step="0.01" value={testForm.price} onChange={(event) => setTestForm({ ...testForm, price: event.target.value })} required /></div><div><label className="field-label" htmlFor="sample-type">Sample type</label><input className="text-input" id="sample-type" value={testForm.sampleType} onChange={(event) => setTestForm({ ...testForm, sampleType: event.target.value })} required /></div><div><label className="field-label" htmlFor="turnaround">Turnaround (hours)</label><input className="text-input" id="turnaround" type="number" min="1" value={testForm.turnaroundHours} onChange={(event) => setTestForm({ ...testForm, turnaroundHours: event.target.value })} required /></div></div>
            <label className="field-label"><input type="checkbox" checked={testForm.homeCollectionAvailable} onChange={(event) => setTestForm({ ...testForm, homeCollectionAvailable: event.target.checked })} /> Home collection available</label>
            <label className="field-label"><input type="checkbox" checked={testForm.available} onChange={(event) => setTestForm({ ...testForm, available: event.target.checked })} /> Available for booking</label>
            <div className="button-row"><button className="button button-primary" disabled={busy || !labs.length}><Plus size={16} /> {editingTestId ? "Save changes" : "Add test"}</button>{editingTestId && <button type="button" className="button button-outline" onClick={() => { setEditingTestId(null); setTestForm(initialTest); }}>Cancel edit</button>}</div>
          </form>
        </div>}

        {isDoctor && <form className="panel profile-form report-search" onSubmit={searchDoctorReports}>
          <div className="form-heading"><span className="form-heading-icon"><FileText size={20} /></span><div><h2>Find authorized patient reports</h2><p>Only reports associated with your verified appointments are returned.</p></div></div>
          <label className="field-label" htmlFor="report-patient">Patient email</label><div className="button-row"><input className="text-input" id="report-patient" type="email" value={doctorPatient} onChange={(event) => setDoctorPatient(event.target.value)} required /><button className="button button-primary" disabled={busy}>Load reports</button></div>
        </form>}

        {canManage && <section className="dashboard-section">
          <div className="section-title-row"><div><p className="eyebrow">SAMPLE WORKFLOW</p><h2>Bookings</h2></div><span className="directory-result">{bookings.length} total</span></div>
          {bookings.length ? <div className="appointment-list">{bookings.map((booking) => <article className="appointment-card panel" key={booking.bookingId}>
            <div className="appointment-card-main"><div className="appointment-card-avatar"><FlaskConical size={20} /></div><div className="appointment-card-info"><h3>{booking.testName} · #{booking.bookingId}</h3><p>{booking.patientUsername} · tracking {booking.trackingCode}</p><div className="appointment-card-meta"><span>{booking.status.replaceAll("_", " ")}</span><span>{booking.homeCollection ? `Home collection: ${booking.collectionAddress}` : booking.sampleType}</span><span>₹{Number(booking.price).toFixed(2)}</span></div></div></div>
            <div className="button-row">{nextStatuses(booking.status).map((status) => <button className="button button-outline button-small" key={status} disabled={busy} onClick={() => moveBooking(booking.bookingId, status)}>{status.replaceAll("_", " ")}</button>)}</div>
            {booking.status === "IN_PROCESS" && <div className="report-upload">
              <label className="field-label" htmlFor={`report-file-${booking.bookingId}`}>Report file (PDF, JPEG or PNG; max 10 MB)</label><input id={`report-file-${booking.bookingId}`} type="file" accept=".pdf,image/jpeg,image/png" onChange={(event) => setUploads((current) => ({ ...current, [booking.bookingId]: { ...current[booking.bookingId], file: event.target.files?.[0] ?? null } }))} />
              <label className="field-label" htmlFor={`report-summary-${booking.bookingId}`}>Result summary</label><textarea className="plain-textarea" id={`report-summary-${booking.bookingId}`} maxLength="2000" rows="2" value={uploads[booking.bookingId]?.summary ?? ""} onChange={(event) => setUploads((current) => ({ ...current, [booking.bookingId]: { ...current[booking.bookingId], summary: event.target.value } }))} />
              <button className="button button-primary button-small" disabled={busy} onClick={() => submitReport(booking.bookingId)}><Upload size={15} /> Upload report and complete</button>
            </div>}
          </article>)}</div> : <div className="empty-state"><h3>No lab bookings</h3><p>Patient bookings will appear here.</p></div>}
        </section>}

        {isPatient && <section className="dashboard-section">
          <div className="section-title-row"><div><p className="eyebrow">TRACKING</p><h2>My bookings</h2></div><span className="directory-result">{bookings.length} total</span></div>
          {bookings.length ? <div className="appointment-list">{bookings.map((booking) => <article className="appointment-card panel" key={booking.bookingId}>
            <div className="appointment-card-main"><div className="appointment-card-avatar"><FlaskConical size={20} /></div><div className="appointment-card-info"><h3>{booking.testName}</h3><p>Tracking code: <strong>{booking.trackingCode}</strong></p><div className="appointment-card-meta"><span>{booking.status.replaceAll("_", " ")}</span><span>{booking.homeCollection ? `Home collection · ${formatDate(booking.preferredCollectionAt)}` : "Visit laboratory"}</span><span>₹{Number(booking.price).toFixed(2)}</span></div></div></div>
          </article>)}</div> : <div className="empty-state"><h3>No bookings yet</h3><p>Choose an available test above to get started.</p></div>}
        </section>}

        {(isPatient || isDoctor) && <section className="dashboard-section">
          <div className="section-title-row"><div><p className="eyebrow">RESULTS</p><h2>{isPatient ? "My reports" : "Authorized reports"}</h2></div></div>
          {(isPatient ? reports : doctorReports).length ? <div className="prescription-grid">{(isPatient ? reports : doctorReports).map((report) => <article className="prescription-card" key={report.reportId}>
            <div className="prescription-card-head"><span className="prescription-icon"><FileText size={19} /></span><div><p className="eyebrow">{formatDate(report.uploadedAt)}</p><h3>{report.testName}</h3></div></div>
            <p>{report.resultSummary || report.fileName}</p>
            <button className="button button-outline button-small" onClick={() => downloadReport(report)}>Download report</button>
          </article>)}</div> : <div className="empty-state"><div className="empty-icon"><FileText size={22} /></div><h3>No reports available</h3><p>Published laboratory reports will appear here.</p></div>}
        </section>}
      </div>
    </DashboardLayout>
  );
}
