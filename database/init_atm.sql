-- Script SQL tham khao (DatabaseManager.java se tu dong chay cac lenh nay khi khoi dong ung dung)
CREATE DATABASE IF NOT EXISTS atm_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE atm_db;

-- 1. Bang luu thong tin tai khoan / the ATM (Checking / Savings, trang thai khoa the, so lan sai PIN)
CREATE TABLE IF NOT EXISTS accounts (
    account_number VARCHAR(20) PRIMARY KEY,
    account_holder VARCHAR(100) NOT NULL,
    account_type VARCHAR(20) NOT NULL,
    pin VARCHAR(10) NOT NULL,
    balance DOUBLE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    failed_attempts INT NOT NULL DEFAULT 0
);

-- 2. Bang luu lich su giao dich
CREATE TABLE IF NOT EXISTS transactions (
    transaction_id VARCHAR(50) PRIMARY KEY,
    account_number VARCHAR(20) NOT NULL,
    transaction_type VARCHAR(30) NOT NULL,
    amount DOUBLE NOT NULL,
    date_time VARCHAR(30) NOT NULL,
    FOREIGN KEY (account_number) REFERENCES accounts(account_number) ON DELETE CASCADE
);

-- 3. Bang luu trang thai ket tien ATM va so luong tung menh gia
CREATE TABLE IF NOT EXISTS atm_vault (
    id INT PRIMARY KEY,
    total_cash DOUBLE NOT NULL,
    count_500k INT NOT NULL,
    count_200k INT NOT NULL,
    count_100k INT NOT NULL,
    count_50k INT NOT NULL
);
