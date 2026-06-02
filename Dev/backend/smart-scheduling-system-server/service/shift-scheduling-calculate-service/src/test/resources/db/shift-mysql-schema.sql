DROP TABLE IF EXISTS shift_user;
DROP TABLE IF EXISTS scheduling_shift;
DROP TABLE IF EXISTS scheduling_date;
DROP TABLE IF EXISTS scheduling_task;
DROP TABLE IF EXISTS operation_log;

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
    dateVoList TEXT,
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

CREATE TABLE operation_log (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    title VARCHAR(100),
    business_type INT,
    method VARCHAR(255),
    detail VARCHAR(255),
    request_method VARCHAR(20),
    operator_type INT,
    oper_name VARCHAR(80),
    enterprise_id BIGINT,
    store_id BIGINT,
    oper_url VARCHAR(255),
    oper_ip VARCHAR(80),
    oper_location VARCHAR(255),
    oper_param TEXT,
    json_result TEXT,
    status INT,
    error_msg TEXT
);
