package service;

import model.Account;
import exception.CardLockedException;
import exception.InvalidAmountException;
import exception.InvalidPinException;
import exception.InsufficientBalanceException;
import exception.ConcurrencyLockException;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

public class AccountService {

    // Deposit money
    public void deposit(Account account, double amount)
            throws InvalidAmountException {

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new InvalidAmountException(
                "Deposit amount must be greater than zero!"
            );
        }

        ReentrantLock lock = account.getTransactionLock();
        lock.lock();
        try {
            if (!account.deposit(amount)) {
                throw new InvalidAmountException("So du tai khoan vuot qua gioi han.");
            }
        } finally {
            lock.unlock();
        }
    }

    // Withdraw money
    public void withdraw(Account account, double amount)
            throws InvalidAmountException, InsufficientBalanceException {

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new InvalidAmountException(
                "Withdrawal amount must be greater than zero!"
            );
        }

        ReentrantLock lock = account.getTransactionLock();
        lock.lock();
        try {
            if (amount > account.getBalance()) {
                throw new InsufficientBalanceException("Insufficient account balance!");
            }
            if (!account.withdraw(amount)) {
                throw new InsufficientBalanceException("Insufficient account balance!");
            }
        } finally {
            lock.unlock();
        }
    }

    public void transfer(Account from, Account to, double amount)
            throws InvalidAmountException, InsufficientBalanceException,
                   ConcurrencyLockException {
        Objects.requireNonNull(from, "from account");
        Objects.requireNonNull(to, "to account");
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new InvalidAmountException("Transfer amount must be greater than zero.");
        }
        if (from == to || Objects.equals(from.getAccountNumber(), to.getAccountNumber())) {
            throw new InvalidAmountException("Cannot transfer to the same account.");
        }

        String fromNumber = Objects.requireNonNull(from.getAccountNumber(), "from account number");
        String toNumber = Objects.requireNonNull(to.getAccountNumber(), "to account number");
        Account first = fromNumber.compareTo(toNumber) < 0 ? from : to;
        Account second = first == from ? to : from;
        ReentrantLock firstLock = first.getTransactionLock();
        ReentrantLock secondLock = second.getTransactionLock();

        TransactionLockManager.lockPair(firstLock, secondLock, "chuyen khoan");
        try {
            double fromBalance = from.getBalance();
            double toBalance = to.getBalance();
            if (amount > fromBalance) {
                throw new InsufficientBalanceException("Insufficient account balance!");
            }
            if (!Double.isFinite(toBalance + amount)) {
                throw new InvalidAmountException("Transfer would exceed the destination balance limit.");
            }
            from.setBalance(fromBalance - amount);
            to.setBalance(toBalance + amount);
        } finally {
            TransactionLockManager.unlockPair(firstLock, secondLock);
        }
    }

    // Doi ma PIN (yeu cau the dang hoat dong, khop PIN cu, PIN moi 4-6 chu so)
    public void changePin(Account account, String oldPin, String newPin)
            throws InvalidPinException, CardLockedException {
        Objects.requireNonNull(account, "account");
        ReentrantLock lock = account.getTransactionLock();
        lock.lock();
        try {
            if (account.isLocked()) {
                throw new CardLockedException("The dang bi khoa, khong the doi ma PIN!");
            }
            if (oldPin == null || !account.getPin().equals(oldPin)) {
                throw new InvalidPinException("Ma PIN hien tai khong chinh xac!");
            }
            if (newPin == null || !newPin.matches("\\d{4,6}")) {
                throw new InvalidPinException("Ma PIN moi phai gom 4 den 6 chu so!");
            }
            if (newPin.equals(oldPin)) {
                throw new InvalidPinException("Ma PIN moi khong duoc trung ma PIN cu!");
            }
            account.setPin(newPin);
        } finally {
            lock.unlock();
        }
    }

    // Check balance
    public double checkBalance(Account account) {
        return account.getBalance();
    }
}
