package model;

import java.util.concurrent.locks.ReentrantLock;

public class Account {

    // Attributes
    private String accountNumber;
    private String accountHolder;
    private String pin;
    protected double balance;
    private boolean locked;
    private int failedAttempts;
    private final ReentrantLock transactionLock = new ReentrantLock();

    // Constructor 3 tham so (giu tuong thich voi code cu)
    public Account(String accountNumber, String accountHolder, double balance) {
        this(accountNumber, accountHolder, balance, "1234", false, 0);
    }

    // Constructor 4 tham so (co ma PIN de xac thuc & luu CSDL)
    public Account(String accountNumber, String accountHolder, double balance, String pin) {
        this(accountNumber, accountHolder, balance, pin, false, 0);
    }

    // Constructor 6 tham so (day du trang thai khoa the & so lan nhap sai PIN)
    public Account(String accountNumber, String accountHolder, double balance,
                   String pin, boolean locked, int failedAttempts) {
        this.accountNumber = accountNumber;
        this.accountHolder = accountHolder;
        this.balance = balance;
        this.pin = pin;
        this.locked = locked;
        this.failedAttempts = failedAttempts;
    }

    // Getters & Setters
    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountHolder() {
        return accountHolder;
    }

    public String getPin() {
        transactionLock.lock();
        try {
            return pin;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setPin(String pin) {
        transactionLock.lock();
        try {
            this.pin = pin;
        } finally {
            transactionLock.unlock();
        }
    }

    public boolean isLocked() {
        transactionLock.lock();
        try {
            return locked;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setLocked(boolean locked) {
        transactionLock.lock();
        try {
            this.locked = locked;
        } finally {
            transactionLock.unlock();
        }
    }

    public int getFailedAttempts() {
        transactionLock.lock();
        try {
            return failedAttempts;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setFailedAttempts(int failedAttempts) {
        transactionLock.lock();
        try {
            this.failedAttempts = Math.max(0, failedAttempts);
        } finally {
            transactionLock.unlock();
        }
    }

    public int incrementFailedAttempts() {
        transactionLock.lock();
        try {
            this.failedAttempts++;
            if (this.failedAttempts >= 3) {
                this.locked = true;
            }
            return this.failedAttempts;
        } finally {
            transactionLock.unlock();
        }
    }

    public void resetSecurityState() {
        transactionLock.lock();
        try {
            this.failedAttempts = 0;
            this.locked = false;
        } finally {
            transactionLock.unlock();
        }
    }

    public ReentrantLock getTransactionLock() {
        return transactionLock;
    }

    public double getBalance() {
        transactionLock.lock();
        try {
            return balance;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setBalance(double balance) {
        transactionLock.lock();
        try {
            this.balance = balance;
        } finally {
            transactionLock.unlock();
        }
    }

    // Deposit money
    public boolean deposit(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            return false;
        }

        transactionLock.lock();
        try {
            if (!Double.isFinite(balance + amount)) {
                return false;
            }
            balance += amount;
            return true;
        } finally {
            transactionLock.unlock();
        }
    }

    // Withdraw money
    public boolean withdraw(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            return false;
        }

        transactionLock.lock();
        try {
            if (amount > balance) {
                return false;
            }
            balance -= amount;
            return true;
        } finally {
            transactionLock.unlock();
        }
    }

    // Display account information
    public void displayInfo() {
        System.out.println("Account Number: " + accountNumber);
        System.out.println("Account Holder: " + accountHolder);
        System.out.println("Balance: " + balance);
        System.out.println("Card Status: " + (locked ? "LOCKED" : "ACTIVE"));
    }
}
