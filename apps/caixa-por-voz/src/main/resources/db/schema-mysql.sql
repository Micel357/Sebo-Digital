CREATE DATABASE caixa_sebo_demo
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE caixa_sebo_demo;

CREATE TABLE operational_expenses (
    id VARCHAR(36) NOT NULL,
    request_key VARCHAR(36) NOT NULL,
    request_fingerprint VARCHAR(64) NOT NULL,
    description VARCHAR(180) NOT NULL,
    category VARCHAR(32) NOT NULL,
    amount_cents BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_operational_expenses_request_key UNIQUE (request_key),
    CONSTRAINT chk_operational_expenses_amount CHECK (amount_cents BETWEEN 1 AND 5000000)
) ENGINE=InnoDB;
