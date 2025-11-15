-- Create tables for ride-sharing application

-- Drivers table
CREATE TABLE IF NOT EXISTS drivers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    license_number VARCHAR(50) NOT NULL UNIQUE,
    vehicle_make VARCHAR(100),
    vehicle_model VARCHAR(100),
    vehicle_year INTEGER,
    vehicle_plate VARCHAR(20),
    status VARCHAR(20) DEFAULT 'OFFLINE' CHECK (status IN ('ONLINE', 'OFFLINE', 'BUSY')),
    rating DECIMAL(3,2) DEFAULT 5.0,
    total_trips INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Riders table
CREATE TABLE IF NOT EXISTS riders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    rating DECIMAL(3,2) DEFAULT 5.0,
    total_trips INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Trips table
CREATE TABLE IF NOT EXISTS trips (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rider_id UUID NOT NULL REFERENCES riders(id),
    driver_id UUID REFERENCES drivers(id),
    status VARCHAR(20) DEFAULT 'REQUESTED' CHECK (status IN ('REQUESTED', 'DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    pickup_latitude DECIMAL(10,8) NOT NULL,
    pickup_longitude DECIMAL(11,8) NOT NULL,
    pickup_address VARCHAR(500),
    destination_latitude DECIMAL(10,8),
    destination_longitude DECIMAL(11,8),
    destination_address VARCHAR(500),
    estimated_fare DECIMAL(10,2),
    actual_fare DECIMAL(10,2),
    distance_km DECIMAL(8,2),
    duration_minutes INTEGER,
    requested_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    accepted_at TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    cancelled_at TIMESTAMP,
    cancellation_reason VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Driver locations table (for historical tracking)
CREATE TABLE IF NOT EXISTS driver_locations (
    id BIGSERIAL PRIMARY KEY,
    driver_id UUID NOT NULL REFERENCES drivers(id),
    latitude DECIMAL(10,8) NOT NULL,
    longitude DECIMAL(11,8) NOT NULL,
    heading DECIMAL(5,2), -- Direction in degrees
    speed DECIMAL(5,2),   -- Speed in km/h
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for better performance
CREATE INDEX IF NOT EXISTS idx_trips_rider_id ON trips(rider_id);
CREATE INDEX IF NOT EXISTS idx_trips_driver_id ON trips(driver_id);
CREATE INDEX IF NOT EXISTS idx_trips_status ON trips(status);
CREATE INDEX IF NOT EXISTS idx_trips_requested_at ON trips(requested_at);
CREATE INDEX IF NOT EXISTS idx_driver_locations_driver_id ON driver_locations(driver_id);
CREATE INDEX IF NOT EXISTS idx_driver_locations_timestamp ON driver_locations(timestamp);
CREATE INDEX IF NOT EXISTS idx_drivers_status ON drivers(status);

-- Insert sample data
INSERT INTO drivers (id, name, phone, email, license_number, vehicle_make, vehicle_model, vehicle_year, vehicle_plate, status) VALUES
('123e4567-e89b-12d3-a456-426614174001', 'John Doe', '+1234567890', 'john.doe@email.com', 'DL123456789', 'Toyota', 'Camry', 2020, 'ABC123', 'ONLINE'),
('123e4567-e89b-12d3-a456-426614174002', 'Jane Smith', '+1234567891', 'jane.smith@email.com', 'DL987654321', 'Honda', 'Civic', 2021, 'XYZ789', 'ONLINE'),
('123e4567-e89b-12d3-a456-426614174003', 'Mike Johnson', '+1234567892', 'mike.johnson@email.com', 'DL456789123', 'Ford', 'Focus', 2019, 'DEF456', 'OFFLINE');

INSERT INTO riders (id, name, phone, email) VALUES
('223e4567-e89b-12d3-a456-426614174001', 'Alice Brown', '+1234567893', 'alice.brown@email.com'),
('223e4567-e89b-12d3-a456-426614174002', 'Bob Wilson', '+1234567894', 'bob.wilson@email.com'),
('223e4567-e89b-12d3-a456-426614174003', 'Carol Davis', '+1234567895', 'carol.davis@email.com');
