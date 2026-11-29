import { CreditCard, Download, FileText, RefreshCw, ShieldCheck } from "lucide-react";
import { useCallback, useEffect, useState } from "react";
import DashboardLayout from "../components/DashboardLayout.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import {
  createInvoice,
  createPaymentOrder,
  downloadInvoice,
  getMyInvoices,
  getMyPayments,
  verifyPayment,
} from "../services/paymentService.js";

const RAZORPAY_CHECKOUT_URL = "https://checkout.razorpay.com/v1/checkout.js";
let razorpayLoadPromise;

function loadRazorpay() {
  if (window.Razorpay) return Promise.resolve(true);
  if (razorpayLoadPromise) return razorpayLoadPromise;
  razorpayLoadPromise = new Promise((resolve) => {
    const script = document.createElement("script");
    script.src = RAZORPAY_CHECKOUT_URL;
    script.async = true;
    script.onload = () => {
      const loaded = Boolean(window.Razorpay);
      if (!loaded) razorpayLoadPromise = null;
      resolve(loaded);
    };
    script.onerror = () => {
      script.remove();
      razorpayLoadPromise = null;
      resolve(false);
    };
    document.body.appendChild(script);
  });
  return razorpayLoadPromise;
}

function money(amount, currency = "INR") {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency }).format(Number(amount));
}

export default function PaymentCenter() {
  const { user } = useAuth();
  const [invoices, setInvoices] = useState([]);
  const [payments, setPayments] = useState([]);
  const [form, setForm] = useState({
    itemType: "CONSULTATION",
    referenceId: "",
    quantity: "1",
    prescriptionId: "",
  });
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const refresh = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [nextInvoices, nextPayments] = await Promise.all([
        getMyInvoices(),
        getMyPayments(),
      ]);
      setInvoices(nextInvoices);
      setPayments(nextPayments);
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  async function submitInvoice(event) {
    event.preventDefault();
    setError("");
    setNotice("");
    setBusy(true);
    try {
      const item = {
        itemType: form.itemType,
        referenceId: Number(form.referenceId),
        quantity: Number(form.quantity),
      };
      if (form.itemType === "MEDICINE" && form.prescriptionId) {
        item.prescriptionId = Number(form.prescriptionId);
      }
      const invoice = await createInvoice([item]);
      setNotice(`Invoice ${invoice.invoiceNumber} created using current service-side prices.`);
      setForm((current) => ({ ...current, referenceId: "", prescriptionId: "" }));
      await refresh();
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setBusy(false);
    }
  }

  async function payInvoice(invoice) {
    setError("");
    setNotice("");
    setBusy(true);
    try {
      const checkoutLoaded = await loadRazorpay();
      if (!checkoutLoaded) throw new Error("Razorpay Checkout could not be loaded. Check your connection and retry.");

      const order = await createPaymentOrder(invoice.invoiceId);
      const checkout = new window.Razorpay({
        key: order.keyId,
        amount: order.amountMinor,
        currency: order.currency,
        name: "MEDORA",
        description: `Invoice ${invoice.invoiceNumber}`,
        order_id: order.gatewayOrderId,
        handler: async (response) => {
          setBusy(true);
          setError("");
          try {
            const verified = await verifyPayment({
              paymentId: order.paymentId,
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            setNotice(`Payment status: ${verified.paymentStatus}. The server verified the gateway payment.`);
            await refresh();
          } catch (requestError) {
            setError(requestError.message);
          } finally {
            setBusy(false);
          }
        },
        modal: {
          ondismiss: () => setBusy(false),
        },
        theme: { color: "#2563eb" },
      });
      checkout.on("payment.failed", (event) => {
        setError(event.error?.description || "The payment did not complete. You can retry this invoice.");
        setBusy(false);
        refresh();
      });
      checkout.open();
    } catch (requestError) {
      setError(requestError.message);
      setBusy(false);
    }
  }

  async function saveInvoice(invoice) {
    setError("");
    try {
      const blob = await downloadInvoice(invoice.invoiceId);
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `${invoice.invoiceNumber}.pdf`;
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  return (
    <DashboardLayout>
      <div className="dashboard-page">
        <div className="dashboard-topline"><span>Billing workspace</span><span className="dashboard-date">Signed in as {user.name}</span></div>
        <div className="page-title-block">
          <p className="eyebrow">PAYMENTS & INVOICES</p>
          <h1>Billing center</h1>
          <p>Create bills from a verified appointment, lab booking, or medicine listing, then pay securely.</p>
        </div>

        {error && <div className="alert alert-error" role="alert">{error}</div>}
        {notice && <div className="alert alert-success" role="status">{notice}</div>}

        {user && <>
          <section className="panel payment-create-panel">
            <div className="form-heading">
              <span className="form-heading-icon"><FileText size={20} /></span>
              <div><h2>Create an invoice</h2><p>Prices, availability, ownership, and totals are checked by trusted backend services.</p></div>
            </div>
            <form onSubmit={submitInvoice}>
              <div className="form-three-col">
                <label className="field-label">Bill for
                  <select className="select-input" value={form.itemType} onChange={(event) => setForm({ ...form, itemType: event.target.value })}>
                    <option value="CONSULTATION">Doctor consultation</option>
                    <option value="LAB_TEST">Laboratory booking</option>
                    <option value="MEDICINE">Medicine</option>
                  </select>
                </label>
                <label className="field-label">{form.itemType === "CONSULTATION" ? "Appointment ID" : form.itemType === "LAB_TEST" ? "Lab booking ID" : "Medicine ID"}
                  <input className="text-input" type="number" min="1" required value={form.referenceId} onChange={(event) => setForm({ ...form, referenceId: event.target.value })} />
                </label>
                <label className="field-label">Quantity
                  <input className="text-input" type="number" min="1" max="100" required value={form.quantity} onChange={(event) => setForm({ ...form, quantity: event.target.value })} />
                </label>
                {form.itemType === "MEDICINE" && <label className="field-label">Prescription ID (if required)
                  <input className="text-input" type="number" min="1" value={form.prescriptionId} onChange={(event) => setForm({ ...form, prescriptionId: event.target.value })} />
                </label>}
              </div>
              <p className="payment-helper">Do not enter a price. The service ignores client-supplied amounts and calculates the invoice from the selected service record.</p>
              <button className="button button-primary" disabled={busy || loading || !form.referenceId}>Create invoice</button>
            </form>
          </section>

          <section className="panel payment-history-panel">
            <div className="section-title-row">
              <div><p className="eyebrow">YOUR BILLING HISTORY</p><h2>Invoices</h2></div>
              <button className="button button-outline" onClick={refresh} disabled={loading}><RefreshCw size={15} /> Refresh</button>
            </div>
            {loading ? <div className="loading-panel">Loading billing records...</div> : invoices.length ? (
              <div className="payment-invoice-list">
                {invoices.map((invoice) => (
                  <article className="payment-invoice-card" key={invoice.invoiceId}>
                    <div className="payment-invoice-heading">
                      <div><strong>{invoice.invoiceNumber}</strong><span>Invoice #{invoice.invoiceId} · {new Date(invoice.invoiceDate).toLocaleDateString()}</span></div>
                      <span className={`status-badge status-${String(invoice.invoiceStatus).toLowerCase()}`}>{invoice.invoiceStatus}</span>
                    </div>
                    <div className="payment-invoice-summary">
                      <strong>{money(invoice.totalAmount, invoice.currency)}</strong>
                      <span>{invoice.items?.map((item) => `${item.description} × ${item.quantity}`).join(" · ")}</span>
                    </div>
                    <div className="payment-actions">
                      {invoice.invoiceStatus !== "PAID" && <button className="button button-primary" onClick={() => payInvoice(invoice)} disabled={busy}><CreditCard size={16} /> Pay with Razorpay</button>}
                      <button className="button button-outline" onClick={() => saveInvoice(invoice)}><Download size={16} /> Download PDF</button>
                    </div>
                  </article>
                ))}
              </div>
            ) : <div className="empty-state"><p>No invoices yet. Create one above to get started.</p></div>}
          </section>

          <section className="panel payment-history-panel">
            <div className="section-title-row"><div><p className="eyebrow">GATEWAY ACTIVITY</p><h2>Payment history</h2></div></div>
            {payments.length ? <div className="table-responsive"><table><thead><tr><th>Payment</th><th>Invoice</th><th>Amount</th><th>Status</th><th>Method</th><th>Created</th></tr></thead><tbody>
              {payments.map((payment) => <tr key={payment.paymentId}><td>#{payment.paymentId}</td><td>{payment.invoiceNumber ?? `#${payment.invoiceId}`}</td><td>{money(payment.amount, payment.currency)}</td><td><span className={`status-badge status-${String(payment.paymentStatus).toLowerCase()}`}>{payment.paymentStatus}</span></td><td>{payment.paymentMethod ?? "—"}</td><td>{new Date(payment.createdAt).toLocaleString()}</td></tr>)}
            </tbody></table></div> : <div className="empty-state"><p>No payment attempts yet.</p></div>}
          </section>

          <div className="alert alert-info payment-security-note"><ShieldCheck size={17} /> Razorpay secrets stay on the server. Checkout callbacks are not trusted as payment confirmation; the payment service verifies the signature and fetches the actual gateway status.</div>
        </>}
      </div>
    </DashboardLayout>
  );
}
