INSERT INTO enterprise (
    id, create_time, update_time, is_deleted, name, detail, logo
) VALUES
    (1, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 'Test Enterprise', 'enterprise for function test', 'logo.png');

INSERT INTO store (
    id, create_time, update_time, is_deleted, name, enterprise_id, province_id, city_id, region_id, address, size, status
) VALUES
    (10, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Test Store', 1, 11, 12, 13, 'test address', 120.50, 0);

INSERT INTO province_city_region (
    id, create_time, update_time, is_deleted, name, type, parent_id
) VALUES
    (11, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Test Province', 0, -1),
    (12, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Test City', 1, 11),
    (13, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Test Region', 2, 12);

INSERT INTO position (
    id, create_time, update_time, is_deleted, name, description, store_id, parent_id
) VALUES
    (100, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Service Group', 'parent position', 10, 0),
    (101, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Cashier', 'leaf position', 10, 100),
    (102, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Guide', 'leaf position', 10, 0),
    (103, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 1, 'Deleted Leaf', 'deleted position', 10, 0);
