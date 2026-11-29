# MEDORA frontend

The React/Vite client uses MEDORA Auth Service and the API Gateway for authentication and service-backed features. Login and registration require email OTP delivery; patient, doctor, pharmacy, laboratory, and payment data is not authenticated through browser-only demo accounts.

## Run locally

Start MySQL, Eureka, Auth Service, API Gateway, and the backend services used by the pages before starting the frontend. The default API base is `http://localhost:8080`; set `VITE_API_BASE_URL` when the Gateway uses another address.

```powershell
$env:VITE_API_BASE_URL = "http://localhost:8080"
npm install
npm run dev
```

Open the local URL printed by Vite. For a production build:

```powershell
npm run build
```

Auth Service must share its JWT signing secret with the secured backend services and have SMTP configured. Registration and every login require an email OTP. Configure `MEDORA_JWT_SECRET`, `MEDORA_OTP_HASH_SECRET` (at least 32 bytes), `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS`, and `OTP_FROM` in the backend environment. Elevated roles such as `PHARMACIST`, `LAB_STAFF`, and `ADMIN` must be provisioned by an administrator; public registration only creates PATIENT or DOCTOR accounts.

## Service-backed workspaces

- **Patient:** appointments, prescriptions, laboratory bookings and reports, and payment history/invoices.
- **Doctor:** authorized appointments, prescriptions, and patient laboratory reports.
- **Pharmacist:** medicine catalogue, inventory, alerts, and dispensing.
- **Laboratory staff:** test catalogue, booking/sample workflow, and report upload.
- **Admin:** authorized Pharmacy and Laboratory operations.

Payment and invoice requests go through the Gateway; the backend resolves all item prices and ownership. Razorpay Checkout is available only when the Payment Service is configured with test credentials. See [Payment Service setup and API examples](../payment-service/README.md), [Laboratory Service API examples](../laboratory-service/README.md), and [Pharmacy Service setup](../pharmacy-service/README.md).

The home page includes fictional sample doctor cards for presentation. They are not real practitioner records; the doctor directory and profiles use the Practitioner Service. Do not enter real credentials or personal health information into this student project.
