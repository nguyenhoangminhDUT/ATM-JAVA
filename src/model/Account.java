package model;

import java.util.concurrent.locks.ReentrantLock;

public class Account {

    // Attributes
    private String accountNumber;
    private String accountHolder;
    private String pin;
    protected double balance;
    private final ReentrantLock transactionLock = new ReentrantLock();

    // Constructor 3 tham so (giu tuong thich voi code cu)
    public Account(String accountNumber, String accountHolder, double balance) {
        this(accountNumber, accountHolder, balance, "1234");
    }

    // Constructor 4 tham so (co ma PIN de xac thuc & luu CSDL)
    public Account(String accountNumber, String accountHolder, double balance, String pin) {
        this.accountNumber = accountNumber;
        this.accountHolder = accountHolder;
        this.balance = balance;
        this.pin = pin;
    }

    // Getters & Setters
    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountHolder() {
        return accountHolder;
    }

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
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
    }
}
