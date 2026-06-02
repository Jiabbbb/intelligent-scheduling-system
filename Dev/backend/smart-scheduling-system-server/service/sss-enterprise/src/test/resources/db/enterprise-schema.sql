DROP TABLE IF EXISTS position;
DROP TABLE IF EXISTS province_city_region;
DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS enterprise;
DROP TABLE IF EXISTS store;

CREATE TABLE enterprise (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(80),
    detail VARCHAR(255),
    logo VARCHAR(255)
);

CREATE TABLE store (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(50),
    enterprise_id BIGINT,
    province_id BIGINT,
    city_id BIGINT,
    region_id BIGINT,
    address VARCHAR(255),
    size DECIMAL(10, 2),
    status INT
);

CREATE TABLE province_city_region (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(50),
    type INT,
    parent_id BIGINT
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

CREATE TABLE position (
    id BIGINT NOT NULL PRIMARY KEY,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_deleted TINYINT DEFAULT 0,
    name VARCHAR(50),
    description VARCHAR(255),
    store_id BIGINT,
    parent_id BIGINT
);
