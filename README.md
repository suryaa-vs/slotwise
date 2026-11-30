# SlotWise – Smart Appointment & Reservation Platform

A secure, role-based clinic appointment booking backend built using Java 21, Spring Boot, and MySQL.

## Overview

SlotWise is an appointment management platform designed for clinics and diagnostic labs. It allows patients to book, cancel, reschedule, and view appointments while enabling administrators to manage staff, clinic services, and availability.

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

| Component | Technology |
|---|---|
| Language | Java 21 |
| Backend Framework | Spring Boot 4.2.0 |
| Security | Spring Security |
| Authentication | JWT |
| Database | MySQL 8 |
| ORM | Spring Data JPA / Hibernate |
| Database Migrations | Flyway |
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

- Access staff-specific operations permitted by the assigned role
- View staff availability where authorized

### PATIENT

- Register and log in
- Book appointments
- View personal appointment history
- Cancel appointments
- Reschedule appointments

## Appointment Concurrency Handling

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

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/staff` | Create staff account (ADMIN) |
| POST | `/api/services` | Create clinic service (ADMIN) |
| PATCH | `/api/services/{serviceId}/deactivate` | Deactivate service (ADMIN) |
| POST | `/api/staff/availability` | Configure staff availability (ADMIN) |
| GET | `/api/staff/{staffId}/availability` | View staff availability |
| GET | `/api/appointments/my` | View patient appointment history |
| PATCH | `/api/appointments/{appointmentId}/reschedule` | Reschedule appointment (PATIENT) |

For the complete API specification, use Swagger UI after starting the application.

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

Create a MySQL database:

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

For initial administrator creation, configure:

- `APP_BOOTSTRAP_ADMIN_ENABLED=true`
- `ADMIN_NAME`
- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`

The bootstrap administrator password must contain at least 12 characters.

After the initial administrator account is created, disable bootstrap by setting `APP_BOOTSTRAP_ADMIN_ENABLED=false`.

Do not commit actual credentials or secrets.

### 4. Run the application

Windows CMD:

```cmd
set "SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/slotwise_dbs"
set "SPRING_DATASOURCE_USERNAME=your_database_username"
set "SPRING_DATASOURCE_PASSWORD=your_database_password"
set "APP_JWT_SECRET=your_base64_encoded_jwt_secret"
set "APP_JWT_EXPIRATION=86400000"
```

If initial admin creation is required, also configure the bootstrap environment variables in the same CMD session.

Run:

```cmd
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

### 6. API Documentation

Once the application is running, access Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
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

For the initial setup, enable bootstrap and provide all three administrator values.

The bootstrap administrator password must contain at least 12 characters.

After the administrator account is created, set `APP_BOOTSTRAP_ADMIN_ENABLED=false` and restart the application.

Keep `.env` private. Never commit it to Git.

### 2. Start the application

```bash
docker compose up --build -d
```

### 3. Check container status

```bash
docker compose ps
```

### 4. View application logs

```bash
docker compose logs -f app
```

### 5. Stop the application

```bash
docker compose down
```

To remove the database volume as well:

```bash
docker compose down -v
```

**Warning:** Removing volumes permanently deletes the persisted MySQL data.

## Testing

Run the complete test suite:

Windows CMD:

```cmd
.\mvnw.cmd clean test
```

Linux / macOS:

```bash
./mvnw clean test
```

The project includes tests for:

- Authentication and registration
- Appointment service logic
- Appointment controller endpoints
- JWT functionality
- Security configuration
- Role-based authorization
- Unauthorized and forbidden access scenarios
- Concurrent appointment booking
- Appointment update concurrency
- Login account lockout

## Database Migrations

Flyway manages database schema changes and applies versioned migrations during application startup.

Hibernate schema management is configured with validation rather than automatic schema modification.

## Continuous Integration

GitHub Actions is used to automate the build and test workflow.

The CI workflow uses Java 21, Maven, and a MySQL service to execute automated tests.

## Repository

GitHub: https://github.com/suryaa-vs/slotwise

---

**SlotWise – Smart Appointment & Reservation Platform**
