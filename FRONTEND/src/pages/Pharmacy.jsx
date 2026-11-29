import { AlertTriangle, ClipboardList, PackagePlus, Pill, Save } from "lucide-react";
import { useCallback, useEffect, useState } from "react";
import DashboardLayout from "../components/DashboardLayout.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import {
  addMedicineBatch,
  adjustMedicineBatch,
  createMedicine,
  dispenseMedicine,
  getMedicineAudit,
  getMedicines,
  getPharmacyAlerts,
  updateMedicine,
} from "../services/pharmacyService.js";

const emptyMedicine = {
  medicineName: "",
  genericName: "",
  brandName: "",
  category: "",
  description: "",
  strength: "",
  dosageForm: "",
  manufacturer: "",
  unitPrice: "",
  minimumStock: "0",
  requiresPrescription: false,
};

function medicinePayload(form) {
  return {
    ...form,
    unitPrice: Number(form.unitPrice),
    minimumStock: Number(form.minimumStock),
  };
}

export default function Pharmacy() {
  const { user } = useAuth();
  const [medicines, setMedicines] = useState([]);
  const [alerts, setAlerts] = useState({ lowStock: [], expiring: [] });
  const [medicineForm, setMedicineForm] = useState(emptyMedicine);
  const [batchForm, setBatchForm] = useState({ batchNumber: "", expiryDate: "", quantity: "1" });
  const [adjustmentForm, setAdjustmentForm] = useState({ batchNumber: "", quantityDelta: "", reason: "" });
  const [dispenseForm, setDispenseForm] = useState({ medicineId: "", prescriptionId: "", units: "1" });
  const [selectedId, setSelectedId] = useState("");
  const [audit, setAudit] = useState([]);
  const [editingId, setEditingId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const refresh = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [catalog, currentAlerts] = await Promise.all([
        getMedicines(),
        getPharmacyAlerts(),
      ]);
      setMedicines(catalog);
      setAlerts(currentAlerts);
      setSelectedId((current) => current || String(catalog[0]?.medicineId ?? ""));
      setDispenseForm((current) => ({
        ...current,
        medicineId: current.medicineId || String(catalog[0]?.medicineId ?? ""),
      }));
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  async function submitMedicine(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    try {
      if (editingId) {
        await updateMedicine(editingId, medicinePayload(medicineForm));
        setNotice("Medicine details updated and recorded in the audit history.");
      } else {
        const created = await createMedicine(medicinePayload(medicineForm));
        setSelectedId(String(created.medicineId));
        setDispenseForm((current) => ({ ...current, medicineId: String(created.medicineId) }));
        setNotice("Medicine added. Add an inventory batch to make it available.");
      }
      setMedicineForm(emptyMedicine);
      setEditingId(null);
      await refresh();
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  async function submitBatch(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    try {
      await addMedicineBatch(selectedId, {
        ...batchForm,
        quantity: Number(batchForm.quantity),
      });
      setBatchForm({ batchNumber: "", expiryDate: "", quantity: "1" });
      setNotice("Batch received and stock history recorded.");
      await refresh();
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  async function showAudit(medicineId) {
    setSelectedId(String(medicineId));
    setError("");
    try {
      setAudit(await getMedicineAudit(medicineId));
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  async function submitAdjustment(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    try {
      await adjustMedicineBatch(selectedId, adjustmentForm.batchNumber, {
        quantityDelta: Number(adjustmentForm.quantityDelta),
        reason: adjustmentForm.reason,
      });
      setAdjustmentForm({ batchNumber: "", quantityDelta: "", reason: "" });
      setNotice("Stock adjustment and reason recorded in the audit history.");
      await refresh();
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  async function submitDispensation(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    try {
      await dispenseMedicine({
        medicineId: Number(dispenseForm.medicineId),
        prescriptionId: dispenseForm.prescriptionId ? Number(dispenseForm.prescriptionId) : null,
        units: Number(dispenseForm.units),
      });
      setNotice("Dispensation recorded. Stock was allocated from the earliest-expiring valid batch.");
      setDispenseForm((current) => ({ ...current, prescriptionId: "", units: "1" }));
      await refresh();
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  function editMedicine(medicine) {
    setEditingId(medicine.medicineId);
    setMedicineForm({
      medicineName: medicine.medicineName ?? "",
      genericName: medicine.genericName ?? "",
      brandName: medicine.brandName ?? "",
      category: medicine.category ?? "",
      description: medicine.description ?? "",
      strength: medicine.strength ?? "",
      dosageForm: medicine.dosageForm ?? "",
      manufacturer: medicine.manufacturer ?? "",
      unitPrice: String(medicine.unitPrice ?? ""),
      minimumStock: String(medicine.minimumStock ?? 0),
      requiresPrescription: medicine.requiresPrescription,
    });
  }

  return (
    <DashboardLayout>
      <div className="dashboard-page">
        <div className="dashboard-topline"><span>Pharmacy workspace</span><span className="dashboard-date">Signed in as {user.name}</span></div>
        <div className="page-title-block"><p className="eyebrow">CATALOGUE & INVENTORY</p><h1>Pharmacy management</h1><p>Manage medicine details, batch stock, expiry alerts, dispensing and change history.</p></div>
        {error && <div className="alert alert-error" role="alert">{error}</div>}
        {notice && <div className="alert alert-success" role="status">{notice}</div>}

        <section className="panel">
          <div className="form-heading"><span className="form-heading-icon"><Pill size={20} /></span><div><h2>{editingId ? "Update medicine" : "Add medicine"}</h2><p>Prices and product details are saved by the pharmacy service.</p></div></div>
          <form onSubmit={submitMedicine}>
            <div className="form-three-col">
              <label className="field-label">Medicine name<input className="text-input" required value={medicineForm.medicineName} onChange={(event) => setMedicineForm({ ...medicineForm, medicineName: event.target.value })} /></label>
              <label className="field-label">Generic name<input className="text-input" required value={medicineForm.genericName} onChange={(event) => setMedicineForm({ ...medicineForm, genericName: event.target.value })} /></label>
              <label className="field-label">Brand name<input className="text-input" value={medicineForm.brandName} onChange={(event) => setMedicineForm({ ...medicineForm, brandName: event.target.value })} /></label>
              <label className="field-label">Category<input className="text-input" value={medicineForm.category} onChange={(event) => setMedicineForm({ ...medicineForm, category: event.target.value })} /></label>
              <label className="field-label">Strength<input className="text-input" value={medicineForm.strength} onChange={(event) => setMedicineForm({ ...medicineForm, strength: event.target.value })} /></label>
              <label className="field-label">Dosage form<input className="text-input" value={medicineForm.dosageForm} onChange={(event) => setMedicineForm({ ...medicineForm, dosageForm: event.target.value })} /></label>
              <label className="field-label">Manufacturer<input className="text-input" value={medicineForm.manufacturer} onChange={(event) => setMedicineForm({ ...medicineForm, manufacturer: event.target.value })} /></label>
              <label className="field-label">Unit price<input className="text-input" type="number" min="0" step="0.01" required value={medicineForm.unitPrice} onChange={(event) => setMedicineForm({ ...medicineForm, unitPrice: event.target.value })} /></label>
              <label className="field-label">Minimum stock<input className="text-input" type="number" min="0" required value={medicineForm.minimumStock} onChange={(event) => setMedicineForm({ ...medicineForm, minimumStock: event.target.value })} /></label>
            </div>
            <label className="field-label">Description<textarea className="plain-textarea" rows="2" value={medicineForm.description} onChange={(event) => setMedicineForm({ ...medicineForm, description: event.target.value })} /></label>
            <label className="field-label"><input type="checkbox" checked={medicineForm.requiresPrescription} onChange={(event) => setMedicineForm({ ...medicineForm, requiresPrescription: event.target.checked })} /> Requires a prescription</label>
            <button className="button button-primary"><Save size={17} /> {editingId ? "Save changes" : "Create medicine"}</button>
            {editingId && <button className="button" type="button" onClick={() => { setEditingId(null); setMedicineForm(emptyMedicine); }}>Cancel</button>}
          </form>
        </section>

        <div className="form-two-col">
          <section className="panel">
            <div className="form-heading"><span className="form-heading-icon"><PackagePlus size={20} /></span><div><h2>Receive a batch</h2><p>Stock is tracked by batch and expiry date.</p></div></div>
            <form onSubmit={submitBatch}>
              <label className="field-label">Medicine<select className="select-input" required value={selectedId} onChange={(event) => setSelectedId(event.target.value)}>{medicines.map((item) => <option value={item.medicineId} key={item.medicineId}>{item.medicineName}</option>)}</select></label>
              <label className="field-label">Batch number<input className="text-input" required value={batchForm.batchNumber} onChange={(event) => setBatchForm({ ...batchForm, batchNumber: event.target.value })} /></label>
              <label className="field-label">Expiry date<input className="text-input" type="date" required value={batchForm.expiryDate} onChange={(event) => setBatchForm({ ...batchForm, expiryDate: event.target.value })} /></label>
              <label className="field-label">Quantity<input className="text-input" type="number" min="1" required value={batchForm.quantity} onChange={(event) => setBatchForm({ ...batchForm, quantity: event.target.value })} /></label>
              <button className="button button-primary" disabled={!selectedId}>Add batch</button>
            </form>
          </section>
          <section className="panel">
            <div className="form-heading"><span className="form-heading-icon"><ClipboardList size={20} /></span><div><h2>Dispense medicine</h2><p>Prescription medicines require a matching active prescription.</p></div></div>
            <form onSubmit={submitDispensation}>
              <label className="field-label">Medicine<select className="select-input" required value={dispenseForm.medicineId} onChange={(event) => setDispenseForm({ ...dispenseForm, medicineId: event.target.value })}>{medicines.map((item) => <option value={item.medicineId} key={item.medicineId}>{item.medicineName}</option>)}</select></label>
              <label className="field-label">Prescription ID (required for prescription medicines)<input className="text-input" type="number" min="1" value={dispenseForm.prescriptionId} onChange={(event) => setDispenseForm({ ...dispenseForm, prescriptionId: event.target.value })} /></label>
              <label className="field-label">Units<input className="text-input" type="number" min="1" required value={dispenseForm.units} onChange={(event) => setDispenseForm({ ...dispenseForm, units: event.target.value })} /></label>
              <button className="button button-primary" disabled={!medicines.length}>Record dispensation</button>
            </form>
          </section>
        </div>

        <section className="panel">
          <div className="form-heading"><span className="form-heading-icon"><PackagePlus size={20} /></span><div><h2>Adjust batch stock</h2><p>Record losses, corrections, or stock additions with a reason.</p></div></div>
          <form onSubmit={submitAdjustment} className="form-three-col">
            <label className="field-label">Medicine<select className="select-input" required value={selectedId} onChange={(event) => setSelectedId(event.target.value)}>{medicines.map((item) => <option value={item.medicineId} key={item.medicineId}>{item.medicineName}</option>)}</select></label>
            <label className="field-label">Batch number<input className="text-input" required value={adjustmentForm.batchNumber} onChange={(event) => setAdjustmentForm({ ...adjustmentForm, batchNumber: event.target.value })} /></label>
            <label className="field-label">Quantity change (+/-)<input className="text-input" type="number" required min="-100000" max="100000" value={adjustmentForm.quantityDelta} onChange={(event) => setAdjustmentForm({ ...adjustmentForm, quantityDelta: event.target.value })} /></label>
            <label className="field-label">Reason<input className="text-input" required value={adjustmentForm.reason} onChange={(event) => setAdjustmentForm({ ...adjustmentForm, reason: event.target.value })} /></label>
            <button className="button button-primary" disabled={!selectedId || !adjustmentForm.batchNumber}>Adjust stock</button>
          </form>
        </section>

        <section className="panel">
          <div className="section-title-row"><div><p className="eyebrow">LIVE INVENTORY</p><h2>Medicine catalogue</h2></div><button className="button" onClick={refresh}>Refresh</button></div>
          {loading ? <div className="loading-panel">Loading inventory...</div> : medicines.length ? <div className="table-responsive"><table><thead><tr><th>Medicine</th><th>Unit price</th><th>Stock</th><th>Expiry / batch</th><th>Status</th><th>Actions</th></tr></thead><tbody>{medicines.map((medicine) => <tr key={medicine.medicineId}><td><strong>{medicine.medicineName}</strong><br /><small>{medicine.genericName} {medicine.strength}</small></td><td>{Number(medicine.unitPrice).toFixed(2)}</td><td>{medicine.availableStock} / min {medicine.minimumStock}</td><td>{medicine.batchNumber ?? "—"}<br />{medicine.expiryDate ?? "—"}</td><td>{medicine.availabilityStatus}</td><td><button className="button" onClick={() => editMedicine(medicine)}>Edit</button> <button className="button" onClick={() => showAudit(medicine.medicineId)}>History</button></td></tr>)}</tbody></table></div> : <div className="empty-state"><p>No medicines have been added.</p></div>}
        </section>

        <div className="form-two-col">
          <section className="panel">
            <div className="form-heading"><span className="form-heading-icon"><AlertTriangle size={20} /></span><div><h2>Inventory alerts</h2><p>Low stock and batches expired or nearing expiry (within {alerts.expiryAlertDays ?? 30} days).</p></div></div>
            <h3>Low stock</h3>
            {alerts.lowStock.length ? alerts.lowStock.map((item) => <p key={item.medicineId}>{item.medicineName}: {item.availableStock} left (minimum {item.minimumStock})</p>) : <p>No low-stock alerts.</p>}
            <h3>Expired / expiring batches</h3>
            {alerts.expiring.length ? alerts.expiring.map((batch) => <p key={batch.batchId}>{batch.medicine.medicineName} · {batch.batchNumber} · {batch.stockQuantity} units · {batch.expiryDate}</p>) : <p>No expiry alerts.</p>}
          </section>
          <section className="panel">
            <div className="form-heading"><span className="form-heading-icon"><ClipboardList size={20} /></span><div><h2>Medicine audit history</h2><p>Changes are attributable to the authenticated user.</p></div></div>
            {audit.length ? <ul>{audit.map((entry) => <li key={entry.auditId}>{entry.changedAt} · {entry.changedBy} · {entry.changedField}: {entry.oldValue ?? "—"} → {entry.newValue ?? "—"}</li>)}</ul> : <p>Select History beside a medicine to view recorded changes.</p>}
          </section>
        </div>
      </div>
    </DashboardLayout>
  );
}
