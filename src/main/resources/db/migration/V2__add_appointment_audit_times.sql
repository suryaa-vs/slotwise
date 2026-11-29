ALTER TABLE appointment_audit
    ADD COLUMN old_appointment_date DATE NULL,
ADD COLUMN old_start_time TIME NULL,
ADD COLUMN new_appointment_date DATE NULL,
ADD COLUMN new_start_time TIME NULL;