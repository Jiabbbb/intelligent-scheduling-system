INSERT INTO scheduling_task (
    id, create_time, update_time, is_deleted, name, total_minute, total_assigned_minute,
    allocation_ratio, status, scheduling_rule_id, store_id, duration, intervalC, dateVoList,
    calculate_time, start_date, end_date, step_one_alg, step_two_alg, step_two_alg_param,
    type, parent_id, is_publish
) VALUES
    (3001, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 'April Task', 480, 240, 0.500000, 2, 9001, 10, 30, 1, '[]', 10, '2026-04-01', '2026-04-30', 'GOA', 'EASA', '{}', 0, NULL, 1),
    (3002, '2026-06-01 09:00:00', '2026-06-01 09:00:00', 0, 'May Task', 600, 600, 1.000000, 2, 9001, 10, 30, 1, '[]', 8, '2026-05-01', '2026-05-31', 'GOA', 'EASA', '{}', 0, NULL, 0);

INSERT INTO scheduling_date (
    id, create_time, update_time, is_deleted, date, is_need_work, start_work_time, end_work_time, store_id, task_id
) VALUES
    (4001, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, '2026-05-02 00:00:00', 1, '09:00', '18:00', 10, 3001),
    (4002, '2026-05-02 09:00:00', '2026-05-02 09:00:00', 0, '2026-05-03 00:00:00', 1, '09:00', '18:00', 10, 3002);

INSERT INTO scheduling_shift (
    id, create_time, update_time, is_deleted, start_date, end_date, scheduling_date_id,
    meal_start_date, meal_end_date, meal_type, total_minute, shift_type
) VALUES
    (5001, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, '2026-05-02 09:00:00', '2026-05-02 13:00:00', 4001, NULL, NULL, 2, 240, 0),
    (5002, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, '2026-05-02 14:00:00', '2026-05-02 18:00:00', 4001, NULL, NULL, 2, 240, 0),
    (5003, '2026-05-02 09:00:00', '2026-05-02 09:00:00', 0, '2026-05-03 09:00:00', '2026-05-03 13:00:00', 4002, NULL, NULL, 2, 240, 0);

INSERT INTO shift_user (
    id, create_time, update_time, is_deleted, shift_id, user_id, position_id
) VALUES
    (6001, '2026-05-01 09:00:00', '2026-05-01 09:00:00', 0, 5001, 1001, 101);
