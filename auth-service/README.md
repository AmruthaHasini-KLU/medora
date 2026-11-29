# MEDORA Auth Service

Auth Service is the shared identity provider for MEDORA. It listens on port `8081`, stores users and OTP challenges in PostgreSQL database `medora_auth_db`, and registers with Eureka. It issues one-hour, role-bearing JWTs only after email OTP verification. The API returns the authenticated user profile, not the token; the token is set in an HttpOnly `MEDORA_ACCESS` cookie and bridged by the API Gateway.

## Configure and run

Requirements: Java 21, PostgreSQL, and the MEDORA Eureka server. Create the database:

```sql
CREATE DATABASE medora_auth_db;
```

In PowerShell, configure shared JWT and OTP signing secrets, database access, and an SMTP account. Keep these values outside source control. The JWT secret must be at least 32 bytes and identical in every service validating MEDORA tokens; the OTP hash secret must also be at least 32 bytes.

```powershell
$env:MEDORA_AUTH_DB_USERNAME = "postgres"
$env:MEDORA_AUTH_DB_PASSWORD = "<your-local-PostgreSQL-password>"
$env:MEDORA_JWT_SECRET = "<shared-secret-of-at-least-32-bytes>"
$env:MEDORA_OTP_HASH_SECRET = "<separate-secret-of-at-least-32-bytes>"
$env:SMTP_HOST = "<your-SMTP-host>"
$env:SMTP_PORT = "587"
$env:SMTP_USERNAME = "<your-SMTP-username>"
$env:SMTP_PASSWORD = "<your-SMTP-password>"
$env:SMTP_AUTH = "true"
$env:SMTP_STARTTLS = "true"
$env:OTP_FROM = "no-reply@example.test"
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

The service cannot deliver OTP messages until SMTP is configured. For HTTPS deployments, set `AUTH_COOKIE_SECURE=true`; do not disable Secure cookies outside local HTTP development. Browser clients should use the API Gateway (default `http://localhost:8080`), which forwards the HttpOnly cookie as a bearer token and enforces CSRF on authenticated write requests.

## Authentication flows

All paths below are under `/auth`. Registration and login return HTTP `202` with an OTP challenge. The six-digit code is sent to the registered email and must be submitted before a session is established.

### Register PATIENT or DOCTOR — `POST /auth/register`

Public registration only accepts PATIENT or DOCTOR roles. Elevated roles must be created by an authenticated ADMIN using `/auth/admin/users`.

```json
{
  "username": "patient@example.test",
  "password": "StrongPassword123!",
  "name": "Example Patient",
  "phone": "+15550100",
  "role": "PATIENT"
}
```

### Start login — `POST /auth/login`

```json
{
  "username": "patient@example.test",
  "password": "StrongPassword123!"
}
```

### Resend code — `POST /auth/otp/resend`

```json
{
  "challengeId": "<challenge-id-from-login-or-registration>"
}
```

### Verify code — `POST /auth/otp/verify`

```json
{
  "challengeId": "<challenge-id>",
  "code": "123456"
}
```

On successful login verification, the response sets the session cookies. Registration verification confirms the account and instructs the user to log in. OTPs expire after five minutes by default and have resend, hourly send, and failed-attempt limits configurable through `OTP_EXPIRY_MINUTES`, `OTP_RESEND_COOLDOWN_SECONDS`, `OTP_MAX_SENDS_PER_HOUR`, and `OTP_MAX_ATTEMPTS`.

### Request and complete a password reset

`POST /auth/password-reset/request` uses a generic response regardless of whether the username exists:

```json
{
  "username": "patient@example.test"
}
```

Complete the reset with `POST /auth/password-reset`:

```json
{
  "challengeId": "<challenge-id>",
  "code": "123456",
  "newPassword": "NewStrongPassword123!"
}
```

### Session and account endpoints

| Method | Path | Access | Purpose |
|---|---|---|---|
| GET | `/auth/me` | Authenticated | Return the current user's trusted profile and role |
| PUT | `/auth/me` | Authenticated | Update the current user's name and phone |
| POST | `/auth/logout` | Authenticated session | Clear access and CSRF cookies |
| POST | `/auth/admin/users` | ADMIN | Provision PATIENT, DOCTOR, PHARMACIST, LAB_STAFF, or ADMIN |

Use the shared `MEDORA_JWT_SECRET` and role claim to validate requests in backend services. Never accept role or patient identity from React for authorization; obtain identity and role from the validated session/JWT.
