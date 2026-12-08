-- V17: Add composite covering indexes for high-frequency pagination & inventory queries

-- 1. Supplier: narrow composite index for COUNT(*) and status-filtered pagination without full PK scan
CREATE INDEX idx_supplier_status_id ON supplier (status, supplier_id);

-- 2. Inventory: composite covering index eliminating Using filesort & table lookups on material inventory queries
CREATE INDEX idx_inventory_mat_updated_cov
    ON inventory (material_id, updated_time, location_id, batch_no, quantity, locked_quantity);

-- 3. Inventory: index on updated_time for unfiltered list ORDER BY updated_time DESC
CREATE INDEX idx_inventory_updated ON inventory (updated_time);

-- 4. Material: composite covering index for status-filtered pagination
CREATE INDEX idx_material_status_id_cov
    ON material (status, material_id, material_code, material_name);
