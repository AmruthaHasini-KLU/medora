# Laboratory Management Service

Independent MEDORA microservice for laboratory registration, test catalogue and pricing, bookings, sample tracking, and report storage. It owns the `medora_laboratory_db` database and does not depend on Pharmacy. The gateway route is `/api/laboratory/**`.

## Run and test

Requirements: Java 21, PostgreSQL, and the MEDORA Eureka server. Create the database before startup:

```sql
CREATE DATABASE medora_laboratory_db;
```

In PowerShell, use the same signing secret configured for MEDORA Auth and Pharmacy. Do not commit the secret:

```powershell
$env:MEDORA_JWT_SECRET = "<same secret used by the Auth service>"
$env:LABORATORY_DB_USERNAME = "postgres"
$env:MEDORA_LABORATORY_DB_PASSWORD = "<your local PostgreSQL password>"
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The service listens on port `8087`, registers as `laboratory-service`, and uses `http://localhost:8084` for appointment verification by default. Override `LABORATORY_DB_URL`, `EUREKA_SERVER_URL`, and `APPOINTMENT_SERVICE_URL` for other local environments. Use the same JWT secret as Auth with at least 48 bytes for HS384.

Use an access token issued by the existing Auth service for every API request. `ADMIN` and `LAB_STAFF` accounts must be provisioned by a trusted operator; they cannot be self-registered through the public Auth flow. All request examples below assume:

```text
Authorization: Bearer <MEDORA access token>
Content-Type: application/json
```

## Endpoints

| Method | Path | Allowed role(s) | Purpose |
|---|---|---|---|
| GET | `/api/laboratory/labs` | All four roles | List laboratories |
| POST | `/api/laboratory/labs` | ADMIN | Register a laboratory |
| PUT | `/api/laboratory/labs/{labId}` | ADMIN | Update a laboratory |
| GET | `/api/laboratory/tests` | All four roles | List currently available tests |
| GET | `/api/laboratory/tests/manage` | LAB_STAFF, ADMIN | List available and unavailable tests for management |
| POST | `/api/laboratory/tests` | LAB_STAFF, ADMIN | Add a test and set its price |
| PUT | `/api/laboratory/tests/{testId}` | LAB_STAFF, ADMIN | Update test details, price or availability |
| GET | `/api/laboratory/tests/{testId}/price` | All four roles | Secure price lookup for a future Payment service |
| POST | `/api/laboratory/bookings` | PATIENT | Book a test; patient identity comes from JWT |
| GET | `/api/laboratory/bookings/me` | PATIENT | List the authenticated patient's bookings |
| GET | `/api/laboratory/bookings` | LAB_STAFF, ADMIN | List bookings for sample processing |
| GET | `/api/laboratory/bookings/{bookingId}` | Owner, authorized DOCTOR, LAB_STAFF, ADMIN | View booking and sample tracking |
| GET | `/api/laboratory/bookings/{bookingId}/verification` | Owner, LAB_STAFF, ADMIN | Verify booking, server price snapshot and payment eligibility |
| PUT | `/api/laboratory/bookings/{bookingId}/status` | LAB_STAFF, ADMIN | Advance collection/processing status or cancel an eligible booking |
| POST | `/api/laboratory/bookings/{bookingId}/reports` | LAB_STAFF, ADMIN | Upload a PDF, JPEG or PNG report (multipart form) |
| GET | `/api/laboratory/reports/{reportId}` | Owner, authorized DOCTOR, LAB_STAFF, ADMIN | Download report file |
| GET | `/api/laboratory/patients/me/reports` | PATIENT | Patient's own report history |
| GET | `/api/laboratory/patients/{patientUsername}/reports` | DOCTOR | Reports linked to appointments belonging to this doctor and patient |

`GET /tests/{testId}/price` and `GET /bookings/{bookingId}/verification` are authenticated laboratory-owned APIs for a future Payment service. A Payment service can forward the patient's MEDORA bearer token; the verification response uses the immutable price captured at booking and marks only `BOOKED` bookings as payable. The frontend never supplies an amount.

Doctor access to a report is granted only when the booking has an `appointmentId` and the existing Appointment service confirms both its `patientId` and `practitionerId`. The patient username in the laboratory booking must match the appointment patient ID. If this project's account identifier and appointment patient ID are different, that association must be established before the doctor can access the report.

## Postman request bodies

### Register laboratory — `POST /api/laboratory/labs` (ADMIN)

```json
{
  "labName": "Medora Central Laboratory",
  "address": "10 Health Avenue",
  "phone": "+1-555-0100",
  "email": "central-lab@medora.test",
  "active": true
}
```

### Add or update a test — `POST /api/laboratory/tests` or `PUT /api/laboratory/tests/{testId}` (LAB_STAFF/ADMIN)

```json
{
  "labId": 1,
  "testCode": "CBC",
  "testName": "Complete Blood Count",
  "description": "Routine complete blood count",
  "price": 35.00,
  "sampleType": "Blood",
  "homeCollectionAvailable": true,
  "turnaroundHours": 24,
  "available": true
}
```

### Book a test — `POST /api/laboratory/bookings` (PATIENT)

Drop-off:

```json
{
  "testId": 1,
  "homeCollection": false
}
```

Home sample collection:

```json
{
  "testId": 1,
  "homeCollection": true,
  "collectionAddress": "25 Example Street",
  "preferredCollectionAt": "2026-12-01T10:30:00",
  "appointmentId": 42
}
```

`appointmentId` is optional. When supplied, the Appointment service must verify that the authenticated patient owns it. Do not send `patientUsername` or a price; both are server-derived.

### Advance sample status — `PUT /api/laboratory/bookings/{bookingId}/status` (LAB_STAFF/ADMIN)

Allowed transitions are `BOOKED` → `SAMPLE_COLLECTED` → `IN_PROCESS`; cancellation is allowed from `BOOKED` or `SAMPLE_COLLECTED`. Uploading a report moves an `IN_PROCESS` booking to `COMPLETED`.

```json
{
  "status": "SAMPLE_COLLECTED"
}
```

### Upload a report — `POST /api/laboratory/bookings/{bookingId}/reports` (LAB_STAFF/ADMIN)

Use Postman's **form-data** body with:

| Key | Type | Example |
|---|---|---|
| `file` | File | `cbc-result.pdf` |
| `summary` | Text | `Report reviewed by laboratory staff` |

Maximum file size is 10 MB. Only PDF, JPEG, and PNG content types are accepted. Reports are stored in the separate Laboratory database and downloaded through `GET /api/laboratory/reports/{reportId}`.
