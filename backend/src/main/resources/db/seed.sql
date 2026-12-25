-- InfraResolve Initial Reference Data (Phase 2)
-- Safe to run multiple times without creating duplicates.

BEGIN;

INSERT INTO departments (name, description, active, created_at)
VALUES
    ('Electrical', 'Handles power outages, wiring, lighting, and electrical equipment issues.', TRUE, CURRENT_TIMESTAMP),
    ('Maintenance', 'Handles furniture, doors, windows, civil repairs, and building damage.', TRUE, CURRENT_TIMESTAMP),
    ('IT Support', 'Handles Wi-Fi, campus network, lab computers, and projector issues.', TRUE, CURRENT_TIMESTAMP),
    ('Water and Plumbing', 'Handles water leakage, pipe repairs, drinking water, and washroom plumbing.', TRUE, CURRENT_TIMESTAMP),
    ('Housekeeping', 'Handles cleanliness, sanitation, and waste management.', TRUE, CURRENT_TIMESTAMP)
ON CONFLICT (name) DO NOTHING;

INSERT INTO categories (name, description, department_id, active, created_at)
SELECT v.name, v.description, d.id, TRUE, CURRENT_TIMESTAMP
FROM (
    VALUES
        ('Power Failure', 'Blackouts, tripped breakers, or power socket failures.', 'Electrical'),
        ('Light or Fan Issue', 'Non-working lights, ceiling fans, or switches.', 'Electrical'),
        ('Broken Furniture', 'Damaged desks, chairs, benches, or boards.', 'Maintenance'),
        ('Building Damage', 'Cracked walls, broken doors, windows, or flooring.', 'Maintenance'),
        ('Wi-Fi Issue', 'Weak signal, dropped connections, or dead access points.', 'IT Support'),
        ('Computer or Network Issue', 'Lab PC faults, Ethernet ports, or classroom AV/projector issues.', 'IT Support'),
        ('Water Leakage', 'Leaking taps, pipes, roofs, or tanks.', 'Water and Plumbing'),
        ('Water Supply Issue', 'No water supply or low pressure in washrooms/coolers.', 'Water and Plumbing'),
        ('Unclean Area', 'Classrooms, corridors, or washrooms needing cleaning.', 'Housekeeping'),
        ('Waste Management', 'Overflowing dustbins or uncollected waste.', 'Housekeeping')
) AS v(name, description, department_name)
JOIN departments d ON d.name = v.department_name
ON CONFLICT (name) DO NOTHING;

COMMIT;
