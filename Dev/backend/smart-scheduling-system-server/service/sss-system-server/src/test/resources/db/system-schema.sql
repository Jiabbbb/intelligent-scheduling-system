DROP TABLE IF EXISTS user_position;
DROP TABLE IF EXISTS role_menu;
DROP TABLE IF EXISTS user_role;
DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS login_log;
DROP TABLE IF EXISTS menu;
DROP TABLE IF EXISTS role;
DROP TABLE IF EXISTS user;

CREATE TABLE user (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(50),
    phone VARCHAR(50),
    mail VARCHAR(100),
    enterprise_id BIGINT,
    store_id BIGINT,
    type INT,
    username VARCHAR(50),
    password VARCHAR(100),
    openid VARCHAR(100),
    wechat_name VARCHAR(100),
    wechat_avatar VARCHAR(255),
    qq VARCHAR(50),
    nickname VARCHAR(50),
    gender INT,
    age INT,
    avatar VARCHAR(255),
    status INT,
    work_day_preference VARCHAR(100),
    work_time_preference VARCHAR(100),
    shift_length_preference_one_day VARCHAR(100),
    shift_length_preference_one_week VARCHAR(100)
);

CREATE TABLE role (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(80),
    description VARCHAR(255),
    type INT,
    enterprise_id BIGINT,
    store_id BIGINT
);

CREATE TABLE menu (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    parent_id BIGINT,
    name VARCHAR(80),
    type INT,
    path VARCHAR(255),
    component VARCHAR(255),
    perms VARCHAR(255),
    icon VARCHAR(80),
    sort INT,
    status INT
);

CREATE TABLE user_role (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    role_id BIGINT,
    user_id BIGINT
);

CREATE TABLE role_menu (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    role_id BIGINT,
    menu_id BIGINT
);

CREATE TABLE user_position (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    user_id BIGINT,
    position_id BIGINT
);

CREATE TABLE login_log (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    username VARCHAR(80),
    ipaddr VARCHAR(80),
    status INT,
    msg VARCHAR(255),
    browser VARCHAR(80),
    os VARCHAR(80),
    access_time DATETIME,
    enterprise_id BIGINT,
    store_id BIGINT
);

CREATE TABLE operation_log (
    id BIGINT NOT NULL PRIMARY KEY,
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
