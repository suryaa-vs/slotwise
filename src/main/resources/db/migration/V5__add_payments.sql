CREATE TABLE payments (
                          id BIGINT NOT NULL AUTO_INCREMENT,
                          appointment_id BIGINT NOT NULL,
                          patient_id BIGINT NOT NULL,
                          order_ref VARCHAR(100) NOT NULL,
                          transaction_ref VARCHAR(100) NULL,
                          payment_method VARCHAR(20) NULL,
                          signature VARCHAR(255) NULL,
                          amount_paise BIGINT NOT NULL,
                          currency VARCHAR(10) NOT NULL DEFAULT 'INR',
                          status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                          failure_reason VARCHAR(255) NULL,
                          paid_at TIMESTAMP NULL,
                          created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                          PRIMARY KEY (id),
                          UNIQUE KEY uk_payments_order_ref (order_ref),
                          UNIQUE KEY uk_payments_transaction_ref (transaction_ref),
                          CONSTRAINT fk_payments_appointment
                              FOREIGN KEY (appointment_id) REFERENCES appointments(id),
                          CONSTRAINT fk_payments_patient
                              FOREIGN KEY (patient_id) REFERENCES users(id),
                          INDEX idx_payments_appointment (appointment_id),
                          INDEX idx_payments_patient (patient_id)
);