# Pharmacy Management Service

Spring Boot 3.3.4 / Java 21 service on port 8088. It stores medicine catalogue, batch, audit, and dispensation data in the separate PostgreSQL database `medora_pharmacy_db` and registers with Eureka as `pharmacy-service`.

All `/api/pharmacy/**` requests require a valid JWT signed with the same `MEDORA_JWT_SECRET` as Auth Service. Catalogue reads allow PATIENT, DOCTOR, PHARMACIST, and ADMIN; inventory changes, alerts, audit history, and dispensing are limited to PHARMACIST and ADMIN. Prescription medicines are verified against the existing `GET /api/prescriptions/{id}` API before stock is deducted. Stock is dispensed earliest-expiring-first, and expired batches are not sellable.

Medicine fields include `medicineId`, `medicineName`, `genericName`, `brandName`, `category`, `description`, `strength`, `dosageForm`, `manufacturer`, `unitPrice`, `availableStock`, `minimumStock`, `batchNumber`, `expiryDate`, `requiresPrescription`, `availabilityStatus`, `lastUpdatedAt`, and `updatedBy`. Catalogue, batch/stock, and price changes are written to `medicine_audit_history`.

## Configure and run (PowerShell)

Create the database with PostgreSQL:

```powershell
psql -U postgres -c "CREATE DATABASE medora_pharmacy_db;"
```

In one PowerShell session, configure a signing key and database settings. Use the same signing key when starting Auth Service; do not place it in source control or expose it to React.

```powershell
$secretBytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($secretBytes)
$env:MEDORA_JWT_SECRET = [Convert]::ToBase64String($secretBytes)
$env:PHARMACY_DB_USERNAME = "postgres"
$env:MEDORA_PHARMACY_DB_PASSWORD = "<your-local-PostgreSQL-password>"
```

From `pharmacy-service`:

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
.\mvnw.cmd spring-boot:run
```

Start Discovery Server, Auth Service, Prescription Service, and API Gateway on their configured ports as well. The gateway exposes `/api/pharmacy/**` and allows the Vite development origin `http://localhost:5173` by default; override it with `FRONTEND_ORIGIN` as required.

The existing Auth Service public registration supports PATIENT and DOCTOR only. A trusted operator must provision PHARMACIST/ADMIN roles; the Pharmacy UI does not offer self-registration for elevated roles. Existing legacy plaintext Auth passwords are upgraded to BCrypt when successfully used to log in.

## Pharmacy API

- `GET /api/pharmacy/medicines` and `GET /api/pharmacy/medicines/{medicineId}` — authenticated catalogue access.
- `POST /api/pharmacy/medicines`, `PUT /api/pharmacy/medicines/{medicineId}` — pharmacist/admin catalogue management.
- `GET|POST /api/pharmacy/medicines/{medicineId}/batches` — inspect/add stock batches.
- `POST /api/pharmacy/medicines/{medicineId}/batches/{batchNumber}/adjustments` — change batch stock with a required reason.
- `GET /api/pharmacy/medicines/{medicineId}/audit` — medicine audit history.
- `GET /api/pharmacy/alerts` — low-stock and expired/nearing-expiry alerts.
- `POST /api/pharmacy/dispensations`, `GET /api/pharmacy/dispensations` — record and inspect dispensing history.

The frontend sends medicine and stock data only to the backend; payment totals are not accepted from the browser by this service.
