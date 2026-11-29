# MEDORA Payment Service

Independent Spring Boot 3.3.4 / Java 21 service for invoices, Razorpay orders, verified payment status, refunds, and invoice PDFs. It listens on port `8086`, owns `medora_payment_db`, and registers with Eureka as `payment-service`. It does not read or write another service's database.

## Database and configuration

Create the PostgreSQL database; Hibernate creates/updates service tables:

```sql
CREATE DATABASE medora_payment_db;
```

Default JDBC URL is `jdbc:postgresql://localhost:5432/medora_payment_db`. Configure these environment variables before starting the service:

| Variable | Required | Default / purpose |
| --- | --- | --- |
| `PAYMENT_DB_URL` | No | `jdbc:postgresql://localhost:5432/medora_payment_db` |
| `PAYMENT_DB_USERNAME` | No | PostgreSQL username; defaults to `postgres` |
| `MEDORA_PAYMENT_DB_PASSWORD` | Yes | PostgreSQL password |
| `MEDORA_JWT_SECRET` | Yes | Same signing secret used by Auth Service |
| `EUREKA_SERVER_URL` | No | `http://localhost:8761/eureka/` |
| `APPOINTMENT_SERVICE_URL` | No | `http://localhost:8084` |
| `PATIENT_SERVICE_URL` | No | `http://localhost:8082` |
| `PRACTITIONER_SERVICE_URL` | No | `http://localhost:8083` |
| `PRESCRIPTION_SERVICE_URL` | No | `http://localhost:8085` |
| `LABORATORY_SERVICE_URL` | No | `http://localhost:8087` |
| `PHARMACY_SERVICE_URL` | No | `http://localhost:8088` |
| `MEDORA_RAZORPAY_ENABLED` | No | `false`; set to `true` to enable gateway calls |
| `MEDORA_RAZORPAY_KEY_ID` | When enabled | Razorpay **test** Key ID, beginning `rzp_test_` |
| `MEDORA_RAZORPAY_KEY_SECRET` | When enabled | Server-only Razorpay test secret |
| `MEDORA_RAZORPAY_WEBHOOK_SECRET` | When enabled | Secret configured for the Razorpay webhook |
| `PAYMENT_CURRENCY` | No | `INR` |
| `PAYMENT_TAX_RATE` | No | `0.00` (fractional rate, e.g. `0.18` for 18%) |
| `PAYMENT_INVOICE_PREFIX` | No | `MED` |

`application.properties` supplies the runtime defaults and reads the database, shared JWT, Eureka, downstream-service, and Razorpay values from the environment. The Razorpay secret and webhook secret must never be placed in React or exposed in API responses. The service refuses to start gateway integration when the configured Key ID is not a test key.

## Start

Start PostgreSQL, Eureka, Auth, API Gateway, Patient, Practitioner, Appointment, Prescription, Pharmacy, and Laboratory services first. In PowerShell, from this directory:

```powershell
$env:MEDORA_PAYMENT_DB_PASSWORD = "your-local-postgresql-password"
$env:PAYMENT_DB_USERNAME = "postgres"
$env:MEDORA_JWT_SECRET = "the-same-secret-configured-for-auth-service"
$env:MEDORA_RAZORPAY_ENABLED = "true"
$env:MEDORA_RAZORPAY_KEY_ID = "rzp_test_your_key_id"
$env:MEDORA_RAZORPAY_KEY_SECRET = "your-test-key-secret"
$env:MEDORA_RAZORPAY_WEBHOOK_SECRET = "your-webhook-secret"
.\mvnw.cmd spring-boot:run
```

Keep the Razorpay test credentials in local environment variables or a secret manager, not source control. For development without gateway checkout, leave `MEDORA_RAZORPAY_ENABLED=false`; invoice APIs can still be exercised but order creation will report that the gateway is disabled.

The Gateway forwards `/api/payments/**` and `/api/invoices/**` to the Eureka service ID `PAYMENT-SERVICE`. Existing routes are retained. Run the React app with `VITE_API_BASE_URL=http://localhost:8080` (the default).

## Authorization and trusted prices

All routes below require `Authorization: Bearer <Auth-Service-JWT>` except the Razorpay webhook, which requires a valid Razorpay signature. The signed JWT subject and role are authoritative; clients cannot choose a patient ID or role. Patients can only access billing records for their own subject. Admin-only operations are explicitly identified below. Roles must be assigned through trusted Auth Service administration; public self-registration does not grant ADMIN or PHARMACIST.

Invoice line items reference trusted records only. Consultation price comes from Practitioner Service after checking appointment ownership; lab price and payability come from Laboratory Service; medicine price and current availability come from Pharmacy Service. The browser must not send prices, totals, or patient IDs. Payment checks medicine inventory but does not reserve or decrement stock; fulfillment/dispensing remains the Pharmacy Service's responsibility.

## API endpoints

Use `http://localhost:8080` through the Gateway, or `http://localhost:8086` directly.

| Method and path | Access | Purpose |
| --- | --- | --- |
| `POST /api/payments/invoices` | PATIENT | Create invoice using trusted appointment, lab-booking, or medicine IDs |
| `POST /api/payments/orders` | PATIENT | Create a Razorpay order for an owned invoice |
| `POST /api/payments/verify` | PATIENT | Verify checkout signature and fetch actual gateway payment status |
| `GET /api/payments/{paymentId}` | Owner, ADMIN | Read payment |
| `GET /api/payments/me` | PATIENT | List own payment history |
| `GET /api/payments/status/{paymentId}` | Owner, ADMIN | Read payment status |
| `POST /api/payments/{paymentId}/refund` | ADMIN | Issue a full or partial refund |
| `POST /api/payments/webhook` | Razorpay signature | Process signed, deduplicated gateway events |
| `GET /api/invoices/{invoiceId}` | Owner, ADMIN | Read invoice details |
| `GET /api/invoices/me` | PATIENT | List own invoices |
| `GET /api/invoices/{invoiceId}/download` | Owner, ADMIN | Download invoice PDF |

### Postman examples

Set collection variables:

```text
baseUrl = http://localhost:8080
patientToken = <JWT returned by Auth Service for the patient>
adminToken = <JWT for an authorized administrator>
```

**Create consultation invoice** (`POST {{baseUrl}}/api/payments/invoices`):

Headers: `Authorization: Bearer {{patientToken}}`, `Content-Type: application/json`, and a unique `Idempotency-Key`, for example `invoice-appointment-101-001`.

```json
{
  "items": [
    {
      "itemType": "CONSULTATION",
      "referenceId": 101,
      "quantity": 1
    }
  ]
}
```

`referenceId` is the appointment ID for consultations, lab booking ID for `LAB_TEST`, and medicine ID for `MEDICINE`. Multiple line items may be included. `quantity` must be 1–100. For prescription-only medicine, provide the prescription ID:

```json
{
  "items": [
    {
      "itemType": "MEDICINE",
      "referenceId": 90,
      "quantity": 2,
      "prescriptionId": 501
    }
  ]
}
```

Do not include `unitPrice`, `totalPrice`, or `patientId`; the backend resolves ownership, price, stock/availability, and totals itself.

**Create order** (`POST {{baseUrl}}/api/payments/orders`):

Headers: `Authorization: Bearer {{patientToken}}`, `Content-Type: application/json`, and a unique `Idempotency-Key`.

```json
{
  "invoiceId": 1
}
```

The response contains the public test `keyId`, `gatewayOrderId`, server-calculated amount and currency, and internal `paymentId`. Use those returned values to open Razorpay Checkout; never use a frontend-computed amount.

**Verify Checkout callback** (`POST {{baseUrl}}/api/payments/verify`):

```json
{
  "paymentId": 1,
  "razorpayOrderId": "order_test_...",
  "razorpayPaymentId": "pay_test_...",
  "razorpaySignature": "<signature returned by Razorpay Checkout>"
}
```

The service validates the signature, checks payment and order ownership, fetches the payment from Razorpay, and marks it PAID only after the actual gateway status is captured.

**Refund** (`POST {{baseUrl}}/api/payments/1/refund`):

Headers: `Authorization: Bearer {{adminToken}}`, `Content-Type: application/json`, and a unique `Idempotency-Key`.

```json
{
  "amount": 25.00,
  "reason": "Partial refund approved"
}
```

Omit `amount` for a full refund. Only an authorized ADMIN can issue refunds.

**Webhook** (`POST {{baseUrl}}/api/payments/webhook`): configure Razorpay to send its raw JSON body with `X-Razorpay-Signature`; include `X-Razorpay-Event-Id` when available so duplicate deliveries are safely ignored. Configure the identical webhook secret as `RAZORPAY_WEBHOOK_SECRET`. Do not manually treat an unsigned Postman request as a successful payment.

### Razorpay test-mode steps

1. Create/use a Razorpay test account and copy its test Key ID and Key Secret into the server environment.
2. Set `RAZORPAY_ENABLED=true`; keep Key Secret and Webhook Secret server-side only.
3. Configure the payment webhook URL as `https://<reachable-development-host>/api/payments/webhook`, subscribe to payment captured/failed and refund events, and set the matching webhook secret. A local `localhost` URL is not reachable by Razorpay; use a secured development tunnel when testing webhooks.
4. Sign in through Auth Service with a PATIENT account, create an invoice, create an order, and complete Checkout using Razorpay's published test payment credentials.
5. Confirm the API reports PAID only after backend signature/status validation; inspect `GET /api/payments/me` and `GET /api/invoices/me`, then download the PDF.

## Verification commands

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
```

The test suite uses H2 and mocked service/gateway boundaries; a successful test run is not a live Razorpay transaction. Sandbox Checkout and webhook operation require valid test credentials and service connectivity.
