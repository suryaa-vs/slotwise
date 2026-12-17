# SlotWise – Smart Appointment & Reservation Platform

A full-stack, role-based clinic appointment booking platform built with **Java 21**, **Spring Boot 4.2.0**, **Spring Security (JWT)**, **MySQL 8.0**, **Flyway**, **Docker**, and **Vanilla JavaScript**.

## Live Demo

- **Web App:** [https://slotwise-kcgg.onrender.com](https://slotwise-kcgg.onrender.com)
- **Health Check:** [https://slotwise-kcgg.onrender.com/api/health](https://slotwise-kcgg.onrender.com/api/health)
- **Swagger UI:** [https://slotwise-kcgg.onrender.com/swagger-ui/index.html](https://slotwise-kcgg.onrender.com/swagger-ui/index.html)

> **Note:** Deployed on Render's free Docker tier (connected to managed MySQL 8.0 on Clever Cloud). Free instances spin down after inactivity, so the first request may take 50 seconds or more to wake up. Online checkout runs in built-in **Demo Mode** — no real money is charged.

## Overview

SlotWise helps clinics and diagnostic labs manage end-to-end appointment scheduling with role-based dashboards for **Patients**, **Staff**, and **Administrators**.

The platform focuses on secure stateless authentication, strict role-based authorization, concurrent double-booking prevention, audit logging, and a simulated payment checkout flow backed by server-side HMAC-SHA256 signature verification.

## Key Features

- **Full-Stack Role-Based UI** — Responsive Vanilla HTML/CSS/JS portal with dedicated dashboards for ADMIN, STAFF, and PATIENT roles
- **JWT Authentication & RBAC** — Stateless security with BCrypt password hashing and method-level `@PreAuthorize` authorization
- **Patient Scheduling Portal** — Register, browse active clinic services, check staff availability slots, book, reschedule, cancel, and paginate appointment history
- **Staff Dashboard** — View assigned active weekly availability, inspect paginated patient bookings, and update appointment statuses (`CONFIRMED`, `COMPLETED`, `NO_SHOW`, `CANCELLED`)
- **Admin Management Panel** — Create staff accounts, add/deactivate clinic services, and configure weekly staff availability slots
- **Built-in Demo Payment Gateway** — Simulated UPI/Card checkout modal (no external keys or real money) with server-side INR-to-paise calculation from `services.price`, failure/retry tracking, HMAC-SHA256 signature generation and constant-time verification (`MessageDigest.isEqual`), and automatic `BOOKED → CONFIRMED` status updates
- **Concurrency & Conflict Protection** — Pessimistic locking on staff records during booking/rescheduling, overlap checks, and `@Version` optimistic locking on appointment updates
- **Audit Logging** — Records status changes, old/new appointment dates and times, and the acting user in `appointment_audit`
- **Brute-Force Protection** — Failed login attempt tracking with temporary account lockout
- **Production Readiness** — Centralized exception handling, Spring Boot Actuator health checks, Swagger / OpenAPI docs, Flyway versioned migrations (`V1`–`V5`), GitHub Actions CI, and Docker containerization (non-root user, dynamic port binding, externalized secrets)

## Technology Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Backend | Spring Boot 4.2.0 (Spring Web MVC, Validation) |
| Frontend | Vanilla JavaScript, HTML5, CSS3 |
| Security | Spring Security, JWT (`jjwt` 0.12.6), BCrypt, HMAC-SHA256 |
| Database | MySQL 8.0 |
| ORM | Spring Data JPA, Hibernate (`ddl-auto=validate`) |
| Migrations | Flyway (`V1`–`V5`) |
| API Docs | Swagger / OpenAPI (`springdoc-openapi` 3.2.1) |
| Monitoring | Spring Boot Actuator |
| Testing | JUnit 5, Mockito, Spring Boot Test, Spring Security Test |
| CI & Deployment | GitHub Actions, Docker, Docker Compose, Render, Clever Cloud |
| Build Tool | Maven (with Maven Wrapper) |

## User Roles

### ADMIN

- Create staff accounts
- Create and deactivate clinic services
- Configure weekly staff availability slots
- Access administrator-protected operations

### STAFF

- Log in to the dedicated Staff Dashboard
- View personal active weekly availability slots
- View paginated patient appointments assigned to them
- Update appointment statuses (`BOOKED` → `CONFIRMED` / `COMPLETED` / `NO_SHOW` / `CANCELLED`; `CONFIRMED` → `COMPLETED` / `NO_SHOW` / `CANCELLED`) with audit logging

### PATIENT

- Register and log in
- Browse active clinic services and check staff availability
- Book appointments and complete payment via the built-in Demo Checkout modal (UPI / Card, simulate success or failure, retry later)
- Verify payment records and view payment status badges (`PAID`, `PENDING`, `FAILED`)
- Reschedule or cancel eligible appointments
- View paginated appointment history

## Appointment Booking & Concurrency Handling

SlotWise prevents overlapping appointments for the same staff member through:

1. Database transactions (`READ_COMMITTED` isolation for booking, rescheduling, and staff status updates).
2. Pessimistic locking on the target staff record (`findByIdWithLock`).
3. Staff active status and weekly availability window validation.
4. Existing appointment overlap checks (excluding the current appointment when rescheduling).
5. Appointment persistence and `appointment_audit` logging.

Optimistic locking (`@Version`) further guards appointment updates against stale concurrent modifications.

## Built-in Demo Payment Flow

To keep the live deployment safe and self-contained with zero external gateway keys or real financial charges:

1. Patient creates a `BOOKED` appointment via `POST /api/appointments`.
2. Opening checkout calls `POST /api/payments/orders`, which reads the authoritative `price` directly from MySQL (`services.price`), converts it to integer paise, and creates (or reuses) a `PENDING` record in `payments`.
3. Selecting **UPI (Demo)** or **Card (Demo)** and choosing **Simulate Success** or **Simulate Failure** submits to `POST /api/payments/orders/{orderRef}/complete`.
4. On success, the backend generates a transaction reference and HMAC-SHA256 signature using a sub-key derived from `APP_JWT_SECRET` (or optional `APP_PAYMENT_DEMO_SECRET`), verifies it in constant time, marks the payment `PAID`, updates the appointment from `BOOKED` to `CONFIRMED`, and records an audit entry.
5. On failure, the payment is marked `FAILED` and can be retried from the appointments table (`Retry Pay`).

## Security

- Stateless JWT authentication with role claims.
- BCrypt password hashing.
- Role-based endpoint protection via `@PreAuthorize`.
- Inactive user accounts are rejected from protected endpoints.
- Temporary account lockout after repeated failed login attempts.
- Server-side payment amount calculation and constant-time HMAC-SHA256 verification.
- Safe pagination sort-field whitelisting and page-size capping (`max 50`).
- HTTP `401` for unauthenticated requests and HTTP `403` for insufficient permissions.
- All secrets and credentials supplied via environment variables (kept out of Git).

## API Endpoints

### Auth & Health

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| GET | `/api/health` | Public | Application health check |
| POST | `/api/auth/register` | Public | Patient registration |
| POST | `/api/auth/login` | Public | User login (returns JWT) |
| POST | `/api/auth/staff` | ADMIN | Create staff account |

### Services & Staff Availability

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | `/api/services` | ADMIN | Create clinic service |
| GET | `/api/services` | Authenticated | List active clinic services |
| PATCH | `/api/services/{serviceId}/deactivate` | ADMIN | Deactivate clinic service |
| POST | `/api/staff/availability` | ADMIN | Configure staff availability |
| GET | `/api/staff/availability/my` | STAFF | View logged-in staff's own active availability |
| GET | `/api/staff/{staffId}/availability` | Authenticated | View active availability for a staff member |

### Appointments

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | `/api/appointments` | PATIENT | Book an appointment |
| GET | `/api/appointments/my` | PATIENT | View paginated patient appointment history |
| PATCH | `/api/appointments/{appointmentId}/reschedule` | PATIENT | Reschedule appointment |
| PATCH | `/api/appointments/{appointmentId}/cancel` | PATIENT | Cancel appointment |
| GET | `/api/appointments/staff` | STAFF | View paginated appointments assigned to logged-in staff |
| PATCH | `/api/appointments/{appointmentId}/status` | STAFF | Update appointment status (with audit log) |

### Payments (Demo Mode)

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | `/api/payments/orders` | PATIENT | Create or reuse a `PENDING` demo payment order |
| POST | `/api/payments/orders/{orderRef}/complete` | PATIENT | Simulate payment `SUCCESS` or `FAILURE` (UPI / Card) |
| POST | `/api/payments/verify` | PATIENT | Verify HMAC-SHA256 payment signature |
| GET | `/api/payments/my` | PATIENT | List logged-in patient's payment records |

## Database Migrations

Flyway applies versioned migrations automatically at startup while Hibernate validates the schema (`ddl-auto=validate`):

| Version | File | Description |
|---|---|---|
| V1 | `V1__create_initial_schema.sql` | Creates `users`, `services`, `staff_availability`, `appointments`, and `appointment_audit` |
| V2 | `V2__add_appointment_audit_times.sql` | Adds old/new appointment date and time columns to `appointment_audit` |
| V3 | `V3__add_appointment_version.sql` | Adds optimistic locking `version` column to `appointments` |
| V4 | `V4__add_login_lockout_fields.sql` | Adds `failed_login_attempts` and `locked_until` columns to `users` |
| V5 | `V5__add_payments.sql` | Creates `payments` table with unique order/transaction references and foreign keys |

## Prerequisites

- Java 21
- MySQL 8.0 (for local setup)
- Docker Desktop (for Docker setup)
- Git

Maven is optional because the Maven Wrapper (`mvnw` / `mvnw.cmd`) is included.

## Local Setup

### 1. Clone the repository

```bash
git clone [https://github.com/suryaa-vs/slotwise.git](https://github.com/suryaa-vs/slotwise.git)
cd slotwise
```

### 2. Create the database

```sql
CREATE DATABASE slotwise_dbs;
```

### 3. Configure environment variables

Set the following variables before running locally:

- `SPRING_DATASOURCE_URL` (e.g., `jdbc:mysql://localhost:3306/slotwise_dbs`)
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `APP_JWT_SECRET` (Base64-encoded secret with at least 32 random bytes)
- `APP_JWT_EXPIRATION` (e.g., `86400000` for 24 hours)
- `APP_PAYMENT_DEMO_SECRET` *(optional — defaults to an HMAC sub-key derived from `APP_JWT_SECRET`)*

Keep credentials and secrets out of Git.

### 4. Run the application

Windows CMD:

```cmd
mvnw.cmd spring-boot:run
```

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux / macOS:

```bash
./mvnw spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080) for the UI, [http://localhost:8080/api/health](http://localhost:8080/api/health) for health checks, and [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) for Swagger UI.

## Docker Setup

### 1. Configure environment variables

Create a local `.env` file in the project root using `.env.example` as a reference:

- `DB_PASSWORD`
- `MYSQL_ROOT_PASSWORD`
- `APP_JWT_SECRET`
- `APP_JWT_EXPIRATION`
- `APP_BOOTSTRAP_ADMIN_ENABLED`
- `ADMIN_NAME`
- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`

Keep `.env` private and excluded from Git.

### 2. Bootstrap the initial administrator

For first startup, enable administrator bootstrapping with all three values:

```env
APP_BOOTSTRAP_ADMIN_ENABLED=true
ADMIN_NAME=Clinic Admin
ADMIN_EMAIL=admin-placeholder@example.invalid
ADMIN_PASSWORD=your_strong_admin_password
```

The application creates the admin account during startup when bootstrap is enabled and no account with that email already exists. Once the admin account is created, disable bootstrapping and remove `ADMIN_PASSWORD` from `.env` (or your cloud environment variables):

```env
APP_BOOTSTRAP_ADMIN_ENABLED=false
```

### 3. Build and run with Docker Compose

```powershell
docker compose up --build -d
```

Useful commands:

```powershell
docker compose ps
docker compose logs -f app
docker compose down
```

To remove the database volume as well (permanently deletes persisted MySQL data):

```powershell
docker compose down -v
```

## Production Deployment

- **Application:** Deployed as a Docker Web Service on **Render** (auto-deploys from `master`, dynamic `$PORT` binding, non-root container user, `/api/health` health check).
- **Database:** Hosted on **Clever Cloud** (managed MySQL 8.0) with Flyway running `V1`–`V5` migrations automatically on startup.
- **Post-Deploy Hardening:** Disable `APP_BOOTSTRAP_ADMIN_ENABLED` and remove bootstrap admin credentials once the initial admin account is seeded.

## Testing

Run the test suite:

Windows CMD:

```cmd
mvnw.cmd clean test
```

Windows PowerShell:

```powershell
.\mvnw.cmd clean test
```

Linux / macOS:

```bash
./mvnw clean test
```

Current automated build status: **79/79 tests passing**, covering authentication, appointment services, controllers, JWT functionality, authorization, login lockout, administrator bootstrapping, and concurrent appointment booking.

## Repository

[GitHub – SlotWise](https://github.com/suryaa-vs/slotwise)

---

**SlotWise – Smart Appointment & Reservation Platform**
