# SlotWise – Smart Appointment & Reservation Platform

A secure, role-based appointment booking backend built using Java 21, Spring Boot, Spring Security, JWT, and MySQL.

## Overview

SlotWise is an appointment management platform designed for clinics and diagnostic labs. It allows patients to book, cancel, reschedule, and view appointments while enabling administrators to manage staff, services, and availability.

The application focuses on secure authentication, role-based access control, appointment conflict prevention, concurrency handling, and audit logging.

## Key Features

- JWT-based authentication and authorization
- Role-based access control (ADMIN, STAFF, PATIENT)
- Patient registration and login
- Admin-managed staff and clinic services
- Staff availability management
- Appointment booking, cancellation, and rescheduling
- Patient appointment history with pagination
- Appointment conflict detection
- Concurrent booking protection using pessimistic database locking
- Optimistic locking for appointment updates
- Appointment status and rescheduling audit logging
- Login brute-force protection with temporary account lockout
- Centralized exception handling
- Swagger / OpenAPI documentation
- Database version management using Flyway
- Automated CI workflow using GitHub Actions
- Docker-based application deployment

## Technology Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Backend | Spring Boot |
| Security | Spring Security, JWT |
| Database | MySQL 8 |
| ORM | Spring Data JPA, Hibernate |
| Migrations | Flyway |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| API Documentation | Swagger / OpenAPI |
| Monitoring | Spring Boot Actuator |
| Containerization | Docker, Docker Compose |
| Build Tool | Maven |

## User Roles

### ADMIN

- Create staff accounts
- Manage clinic services
- Configure staff availability
- Access administrator-protected operations

### STAFF

STAFF accounts can be booked and assigned availability by an admin.
No staff-only endpoints yet.

- Staff accounts can be booked for appointments.
- Administrators manage staff availability.
- Staff-specific API endpoints are not implemented yet.

### PATIENT

- Register and log in
- View available clinic services
- Book appointments
- Cancel appointments
- Reschedule appointments
- View appointment history

## Appointment Booking & Concurrency Handling

SlotWise prevents overlapping appointments for the same staff member.

The booking workflow uses:

1. Database transactions.
2. Pessimistic locking on the staff record.
3. Staff availability validation.
4. Existing appointment overlap checks.
5. Appointment persistence and audit logging.

Optimistic locking is also used to protect appointment updates against stale concurrent modifications.

## Security

- Stateless authentication using JWT.
- Password hashing using BCrypt.
- Role-based endpoint protection.
- Method-level authorization using `@PreAuthorize`.
- Inactive user accounts cannot authenticate using JWT.
- Failed login attempts trigger a temporary account lockout.
- Unauthorized requests return HTTP 401.
- Authenticated users without sufficient permissions receive HTTP 403.
- JWT secrets and database credentials are supplied through environment variables.
- Sensitive configuration must never be committed to Git.

## Main API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Patient registration |
| POST | `/api/auth/login` | User login |
| POST | `/api/auth/staff` | Create staff account (ADMIN) |
| POST | `/api/services` | Create service (ADMIN) |
| GET | `/api/services` | List services |
| PATCH | `/api/services/{serviceId}/deactivate` | Deactivate service (ADMIN) |
| POST | `/api/staff/availability` | Configure staff availability (ADMIN) |
| GET | `/api/staff/{staffId}/availability` | View staff availability |
| POST | `/api/appointments` | Book appointment (PATIENT) |
| PATCH | `/api/appointments/{appointmentId}/cancel` | Cancel appointment (PATIENT) |
| GET | `/api/appointments/my` | View patient appointment history |
| PATCH | `/api/appointments/{appointmentId}/reschedule` | Reschedule appointment (PATIENT) |

## Prerequisites

- Java 21
- MySQL 8 (for local setup)
- Docker Desktop (for Docker setup)
- Git

Maven is optional because the Maven Wrapper is included.

## Local Setup

### 1. Clone the repository

```bash
git clone https://github.com/suryaa-vs/slotwise.git
cd slotwise
```

### 2. Create the database

```sql
CREATE DATABASE slotwise_dbs;
```

### 3. Configure environment variables

Configure the following environment variables before starting the application:

- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `APP_JWT_SECRET`
- `APP_JWT_EXPIRATION`

Use a strong Base64-encoded JWT secret containing at least 32 random bytes.

Do not commit actual credentials or secrets.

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

### 5. Health endpoint

Application health:

```text
http://localhost:8080/api/health
```

## Docker Setup

### 1. Configure environment variables

Create a local `.env` file in the project root using `.env.example` as a reference.

Provide values for:

- `DB_PASSWORD`
- `MYSQL_ROOT_PASSWORD`
- `APP_JWT_SECRET`
- `APP_JWT_EXPIRATION`
- `APP_BOOTSTRAP_ADMIN_ENABLED`
- `ADMIN_NAME`
- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`

Keep `.env` private. Never commit it to Git.

### 2. Bootstrap the initial administrator

For initial setup, enable administrator bootstrapping:

```env
APP_BOOTSTRAP_ADMIN_ENABLED=true
ADMIN_NAME=Clinic Admin
After the initial admin account is created, disable bootstrap
and remove ADMIN_PASSWORD from your local .env file.
ADMIN_EMAIL=admin-placeholder@example.invalid
ADMIN_PASSWORD=your_strong_admin_password
```

Provide all three administrator values before starting the application.

The application creates the administrator account during startup when bootstrap is enabled and no account with that email already exists.

After the administrator account has been created successfully, disable bootstrap in `.env`:

```env
APP_BOOTSTRAP_ADMIN_ENABLED=false
```

Keep the administrator password private. Do not commit real credentials to GitHub.

### 3. Start the application

```powershell
docker compose up --build -d
```

### 4. Check container status

```powershell
docker compose ps
```

### 5. View application logs

```powershell
docker compose logs -f app
```

### 6. Stop the application

```powershell
docker compose down
```

To remove the database volume as well:

```powershell
docker compose down -v
```

**Warning:** Removing volumes permanently deletes the persisted MySQL data.

## Testing

Run the complete test suite:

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

The project includes tests for authentication, appointment services, controllers, JWT functionality, authorization, login lockout, administrator bootstrapping, and concurrent appointment booking.

## Database Migrations

Flyway manages database schema changes and applies versioned migrations during application startup.

Hibernate schema management is configured with validation rather than automatic schema modification.

## API Documentation

Once the application is running, access Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
```

## Repository

[GitHub – SlotWise](https://github.com/suryaa-vs/slotwise)

---

**SlotWise – Smart Appointment & Reservation Platform**
