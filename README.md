# SlotWise – Smart Appointment & Reservation Platform

A secure, role-based appointment booking backend built using Java 21, Spring Boot, Spring Security, JWT, and MySQL.

## Overview

SlotWise is an appointment management platform designed for clinics and diagnostic labs. It allows patients to book, cancel, reschedule, and view appointments while enabling administrators and staff to manage services and availability.

The application focuses on secure authentication, role-based access control, appointment conflict prevention, and audit logging.

## Key Features

- JWT-based user authentication and authorization
- Role-based access control (ADMIN, STAFF, PATIENT)
- Patient registration and login
- Admin-managed staff and clinic services
- Staff availability management
- Appointment booking and cancellation
- Appointment rescheduling
- Patient appointment history
- Appointment conflict detection
- Concurrent booking protection using pessimistic database locking
- Appointment status audit logging
- Centralized exception handling
- REST API documentation using Swagger
- Database version management using Flyway
- Paginated patient appointment history with a maximum page size of 50
- Appointment audit history with old and new booking details
- Automated CI workflow using GitHub Actions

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
| Build Tool | Maven |

## User Roles

### ADMIN
- Create and manage staff accounts
- Create and deactivate clinic services
- Configure staff availability
- Access administrator-protected operations

### STAFF
- Staff account and availability management within the configured role permissions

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
1. A database transaction.
2. Pessimistic locking on the staff record.
3. Staff availability validation.
4. Existing appointment overlap checks.
5. Appointment persistence and audit logging.

This protects the booking workflow against concurrent requests attempting to reserve conflicting time slots.


## Security

- Stateless authentication using JWT.
- Password hashing using BCrypt.
- Role-based endpoint protection.
- Method-level authorization using `@PreAuthorize`.
- Inactive user accounts cannot authenticate using JWT.
- Unauthorized requests return HTTP 401.
- Authenticated users without sufficient permissions receive HTTP 403.
- Sensitive configuration is supplied through environment variables.
- Database credentials and JWT secrets must not be committed to Git.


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


## Testing

The project includes unit and integration tests covering:

- Authentication and registration business logic
- Appointment service business logic
- Appointment controller endpoints
- JWT service functionality
- JWT authentication filter
- Security configuration
- Role-based authorization
- Unauthorized and forbidden access scenarios
- Concurrent appointment booking protection

Run the complete test suite:

**Windows PowerShell**
```powershell
.\mvnw.cmd clean test
```

**Linux / macOS**
```bash
./mvnw clean test
```


Run the complete test suite:

```bash
.\mvnw.cmd clean test
```

On Windows PowerShell:

```powershell
.\mvnw.cmd clean test
```

## Local Setup

### Prerequisites

- Java 21
- MySQL 8
- Maven (optional; Maven Wrapper is included)

### Steps

1. Clone the repository:

```bash
git clone https://github.com/suryaa-vs/slotwise.git
```

2. Navigate to the project directory:

```bash
cd slotwise
```

3. Create a MySQL database:

```sql
CREATE DATABASE slotwise_dbs;
```

4. Configure your local database connection and JWT settings in `application-test.properties`.

5. Run the application:

```bash
.\mvnw.cmd spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

6. Access the health endpoint:

```text
http://localhost:8080/api/health
```

### API Documentation

Once the application is running, access Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
```

## Docker Setup

### Prerequisites
- Docker Desktop

### Build the application

On Windows PowerShell:

```powershell
.\mvnw.cmd clean package -DskipTests
```

### Build Docker image

```powershell
docker build -t slotwise .
```

### Run Docker container

```powershell
docker run -p 8080:8080 slotwise
```

The application will be available at:

```text
http://localhost:8080
```

Note: Configure the required database connection and JWT environment variables before running the container. Ensure MySQL is accessible from the container.

## Database Migrations

Flyway manages database schema changes and applies versioned migrations during application startup.

## Repository

[GitHub – SlotWise](https://github.com/suryaa-vs/slotwise)

---

**SlotWise – Smart Appointment & Reservation Platform**

