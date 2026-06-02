INSERT INTO user (
    id, create_time, update_time, is_deleted, name, phone, mail, enterprise_id, store_id,
    type, username, password, nickname, gender, age, status
) VALUES
    (1, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 'System Admin', '13800000000', 'admin@example.com', 1, NULL, 0, 'admin', 'pwd', 'admin', 0, 30, 0),
    (1001, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Member Two', '13800000001', 'member2@example.com', 1, 10, 10, 'member2', 'pwd', 'member2', 0, 20, 0),
    (1002, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Assigned User', '13800000002', 'assigned@example.com', 1, 10, 10, 'assigned', 'pwd', 'assigned', 1, 22, 0),
    (1003, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 1, 'Deleted User', '13800000003', 'deleted@example.com', 1, 10, 10, 'deleted', 'pwd', 'deleted', 1, 22, 0),
    (1004, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'Enterprise Manager', '13800000004', 'manager@example.com', 1, NULL, 1, 'enterprise_manager', 'pwd', 'enterprise_manager', 0, 28, 0);

INSERT INTO role (
    id, create_time, update_time, is_deleted, name, description, type, enterprise_id, store_id
) VALUES
    (1, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 'System Role', 'system role', 0, NULL, NULL),
    (2, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 'Enterprise Role', 'enterprise role', 1, 1, NULL),
    (3, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 'Store Role', 'store role', 2, 1, 10);

INSERT INTO menu (
    id, create_time, update_time, is_deleted, parent_id, name, type, path, component, perms, icon, sort, status
) VALUES
    (200, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 0, 'System Root', 0, '/system', 'Layout', '', 'setting', 1, 0),
    (201, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 200, 'User List Button', 2, '', '', 'bnt.user.list', '', 2, 0),
    (202, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 200, 'Role List Button', 2, '', '', 'bnt.role.list', '', 3, 0),
    (203, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 200, 'Disabled Button', 2, '', '', 'bnt.disabled', '', 4, 1);

INSERT INTO user_role (
    id, create_time, update_time, is_deleted, role_id, user_id
) VALUES
    (300, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 1, 1004),
    (301, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 3, 1002);

INSERT INTO role_menu (
    id, create_time, update_time, is_deleted, role_id, menu_id
) VALUES
    (400, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 1, 200),
    (401, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 1, 201),
    (402, '2026-05-01 08:00:00', '2026-05-01 08:00:00', 0, 1, 202);

INSERT INTO user_position (
    id, create_time, update_time, is_deleted, user_id, position_id
) VALUES
    (2001, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 1002, 3001);

INSERT INTO login_log (
    id, create_time, update_time, is_deleted, username, ipaddr, status, msg, browser, os, access_time, enterprise_id, store_id
) VALUES
    (500, '2026-05-01 10:00:00', '2026-05-01 10:00:00', 0, 'member2', '127.0.0.1', 0, 'login success', 'Chrome', 'Windows', '2026-05-01 10:00:00', 1, 10);

INSERT INTO operation_log (
    id, create_time, update_time, is_deleted, title, business_type, method, detail, request_method, operator_type,
    oper_name, enterprise_id, store_id, oper_url, oper_ip, oper_location, oper_param, json_result, status, error_msg
) VALUES
    (600, '2026-05-01 10:05:00', '2026-05-01 10:05:00', 0, 'User Management', 1, 'save', 'create user', 'POST', 1,
     'admin', 1, 10, '/system/user/save', '127.0.0.1', 'local', '{}', '{}', 0, NULL);
