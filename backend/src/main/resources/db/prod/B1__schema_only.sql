-- V1__init_societycart_schema.sql
-- SocietyCart PostgreSQL 18 Initial Schema with Spatial Coordinates & Tiered Pricing

-- 1. Societies
CREATE TABLE IF NOT EXISTS societies (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    society_code VARCHAR(50) NOT NULL UNIQUE,
    address_line VARCHAR(255) NOT NULL,
    city VARCHAR(100) NOT NULL,
    state VARCHAR(100) NOT NULL,
    postal_code VARCHAR(20) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    geofence_radius_meters DOUBLE PRECISION NOT NULL DEFAULT 500.0,
    delivery_gate_note VARCHAR(255),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_societies_geo ON societies (latitude, longitude);
CREATE INDEX IF NOT EXISTS idx_societies_code ON societies (society_code);

-- 2. Pool Windows (Batched Demand Aggregation Cycles)
CREATE TABLE IF NOT EXISTS pool_windows (
    id UUID PRIMARY KEY,
    society_id UUID NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
    product_id VARCHAR(100) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    product_description TEXT,
    category VARCHAR(100) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    image_url VARCHAR(500),
    base_price NUMERIC(10, 2) NOT NULL,
    current_unit_price NUMERIC(10, 2) NOT NULL,
    current_total_quantity INTEGER NOT NULL DEFAULT 0,
    target_volume_threshold INTEGER NOT NULL DEFAULT 50,
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time TIMESTAMP WITH TIME ZONE NOT NULL,
    expected_delivery_date DATE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_pool_windows_society_id ON pool_windows (society_id);
CREATE INDEX IF NOT EXISTS idx_pool_windows_status ON pool_windows (status);
CREATE INDEX IF NOT EXISTS idx_pool_windows_end_time ON pool_windows (end_time);

-- 3. Dynamic Price Tiers
CREATE TABLE IF NOT EXISTS price_tiers (
    id UUID PRIMARY KEY,
    pool_window_id UUID NOT NULL REFERENCES pool_windows(id) ON DELETE CASCADE,
    tier_level INTEGER NOT NULL,
    min_quantity INTEGER NOT NULL,
    discount_percentage NUMERIC(5, 2) NOT NULL,
    unit_price NUMERIC(10, 2) NOT NULL,
    description VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_price_tiers_pool ON price_tiers (pool_window_id, min_quantity);

-- 4. Pool Orders (Resident Orders)
CREATE TABLE IF NOT EXISTS pool_orders (
    id UUID PRIMARY KEY,
    pool_window_id UUID NOT NULL REFERENCES pool_windows(id) ON DELETE CASCADE,
    order_number VARCHAR(100) NOT NULL UNIQUE,
    resident_name VARCHAR(255) NOT NULL,
    resident_email VARCHAR(255) NOT NULL,
    phone_number VARCHAR(50) NOT NULL,
    flat_number VARCHAR(100) NOT NULL,
    quantity INTEGER NOT NULL,
    initial_unit_price NUMERIC(10, 2) NOT NULL,
    final_settled_unit_price NUMERIC(10, 2),
    total_paid NUMERIC(10, 2) NOT NULL,
    total_savings NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(50) NOT NULL DEFAULT 'CONFIRMED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_pool_orders_window ON pool_orders (pool_window_id);
CREATE INDEX IF NOT EXISTS idx_pool_orders_email ON pool_orders (resident_email);
CREATE INDEX IF NOT EXISTS idx_pool_orders_status ON pool_orders (status);

-- 5. Pool Order Items
CREATE TABLE IF NOT EXISTS pool_order_items (
    id UUID PRIMARY KEY,
    pool_order_id UUID NOT NULL REFERENCES pool_orders(id) ON DELETE CASCADE,
    product_name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL,
    unit_price NUMERIC(10, 2) NOT NULL,
    subtotal NUMERIC(10, 2) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_pool_order_items_order ON pool_order_items (pool_order_id);
