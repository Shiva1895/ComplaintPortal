-- GramConnect Phase 2B - Seed default complaint categories (prototype)
-- Safe insert: avoids duplicates if names already exist.

INSERT INTO complaint_categories (name, description)
VALUES
    ('Water Supply', 'Issues related to drinking water supply and pipelines'),
    ('Road Damage', 'Issues related to damaged roads, potholes, and street repairs'),
    ('Sanitation', 'Issues related to garbage, drainage, and cleanliness'),
    ('Street Light', 'Issues related to street lights and public lighting'),
    ('Other', 'Other village-level civic complaints')
ON CONFLICT (name) DO NOTHING;
