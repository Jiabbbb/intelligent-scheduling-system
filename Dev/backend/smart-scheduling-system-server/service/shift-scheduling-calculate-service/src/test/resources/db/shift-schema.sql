DROP ALIAS IF EXISTS DATE_FORMAT;
CREATE ALIAS DATE_FORMAT FOR "com.dam.dao.H2MysqlFunctions.dateFormat";

DROP TABLE IF EXISTS shift_user;
DROP TABLE IF EXISTS scheduling_shift;
DROP TABLE IF EXISTS scheduling_date;
DROP TABLE IF EXISTS scheduling_task;

CREATE TABLE scheduling_task (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(50),
    total_minute INT,
    total_assigned_minute INT,
    allocation_ratio DECIMAL(10, 6),
    status INT,
    scheduling_rule_id BIGINT,
    store_id BIGINT,
    duration INT,
    intervalC INT,
    dateVoList CLOB,
    calculate_time DECIMAL(10, 0),
    start_date VARCHAR(50),
    end_date VARCHAR(50),
    step_one_alg VARCHAR(100),
    step_two_alg VARCHAR(100),
    step_two_alg_param VARCHAR(2000),
    type INT,
    parent_id BIGINT,
    is_publish INT
);

CREATE TABLE scheduling_date (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    date DATETIME,
    is_need_work INT,
    start_work_time VARCHAR(5),
    end_work_time VARCHAR(5),
    store_id BIGINT,
    task_id BIGINT
);

CREATE TABLE scheduling_shift (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    start_date DATETIME,
    end_date DATETIME,
    scheduling_date_id BIGINT,
    meal_start_date DATETIME,
    meal_end_date DATETIME,
    meal_type INT,
    total_minute INT,
    shift_type INT
);

CREATE TABLE shift_user (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    shift_id BIGINT,
    user_id BIGINT,
    position_id BIGINT
);
