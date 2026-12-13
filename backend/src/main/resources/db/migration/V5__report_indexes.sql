CREATE INDEX idx_bookings_status_business_service_start
    ON bookings (status, business_id, service_id, start_time);

CREATE INDEX idx_bookings_status_business_customer
    ON bookings (status, business_id, customer_id)
    INCLUDE (service_id, start_time);

CREATE INDEX idx_bookings_cancelled_business
    ON bookings (business_id)
    WHERE status = 'CANCELLED';
