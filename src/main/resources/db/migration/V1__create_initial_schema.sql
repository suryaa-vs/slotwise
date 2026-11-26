CREATE TABLE users (
                       id BIGINT NOT NULL AUTO_INCREMENT,
                       full_name VARCHAR(100) NOT NULL,
                       email VARCHAR(150) NOT NULL,
                       password VARCHAR(255) NOT NULL,
                       role VARCHAR(20) NOT NULL,
                       active BOOLEAN NOT NULL DEFAULT TRUE,
                       created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                       PRIMARY KEY (id),
                       UNIQUE KEY uk_users_email (email)
);

CREATE TABLE services (
                          id BIGINT NOT NULL AUTO_INCREMENT,
                          name VARCHAR(100) NOT NULL,
                          description VARCHAR(500),
                          duration_minutes INT NOT NULL,
                          price DECIMAL(10,2) NOT NULL,
                          active BOOLEAN NOT NULL DEFAULT TRUE,
                          created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          PRIMARY KEY (id)
);

CREATE TABLE staff_availability (
                                    id BIGINT NOT NULL AUTO_INCREMENT,
                                    staff_id BIGINT NOT NULL,
                                    day_of_week VARCHAR(10) NOT NULL,
                                    start_time TIME NOT NULL,
                                    end_time TIME NOT NULL,
                                    active BOOLEAN NOT NULL DEFAULT TRUE,
                                    PRIMARY KEY (id),
                                    CONSTRAINT fk_availability_staff
                                        FOREIGN KEY (staff_id) REFERENCES users(id)
);

CREATE TABLE appointments (
                              id BIGINT NOT NULL AUTO_INCREMENT,
                              patient_id BIGINT NOT NULL,
                              staff_id BIGINT NOT NULL,
                              service_id BIGINT NOT NULL,
                              appointment_date DATE NOT NULL,
                              start_time TIME NOT NULL,
                              end_time TIME NOT NULL,
                              status VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
                              created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                              PRIMARY KEY (id),
                              CONSTRAINT fk_appointment_patient
                                  FOREIGN KEY (patient_id) REFERENCES users(id),
                              CONSTRAINT fk_appointment_staff
                                  FOREIGN KEY (staff_id) REFERENCES users(id),
                              CONSTRAINT fk_appointment_service
                                  FOREIGN KEY (service_id) REFERENCES services(id),
                              INDEX idx_staff_schedule (staff_id, appointment_date, start_time),
                              INDEX idx_patient_appointments (patient_id, appointment_date)
);

CREATE TABLE appointment_audit (
                                   id BIGINT NOT NULL AUTO_INCREMENT,
                                   appointment_id BIGINT NOT NULL,
                                   old_status VARCHAR(20),
                                   new_status VARCHAR(20) NOT NULL,
                                   changed_by BIGINT NOT NULL,
                                   changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   PRIMARY KEY (id),
                                   CONSTRAINT fk_audit_appointment
                                       FOREIGN KEY (appointment_id) REFERENCES appointments(id),
                                   CONSTRAINT fk_audit_user
                                       FOREIGN KEY (changed_by) REFERENCES users(id)
);