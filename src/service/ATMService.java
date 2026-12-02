package service;

import model.Account;
import model.AtmVault;
import model.DispenseResult;
import exception.InvalidAmountException;
import exception.InsufficientBalanceException;
import exception.InsufficientCashException;
import exception.ConcurrencyLockException;
import java.util.concurrent.locks.ReentrantLock;

public class ATMService implements IAtmService {

    @Override
    public void withdrawCash(Account account, AtmVault atmVault,
                             double amount)
            throws InvalidAmountException,
                   InsufficientBalanceException,
                   InsufficientCashException,
                   ConcurrencyLockException {
        withdrawCashWithBreakdown(account, atmVault, amount);
    }

    @Override
    public DispenseResult withdrawCashWithBreakdown(Account account, AtmVault atmVault,
                                                     double amount)
            throws InvalidAmountException, InsufficientBalanceException,
                   InsufficientCashException, ConcurrencyLockException {
        if (!Double.isFinite(amount) || amount <= 0 || amount != Math.rint(amount)) {
            throw new InvalidAmountException("Withdrawal amount must be a positive whole number.");
        }

        ReentrantLock accountLock = account.getTransactionLock();
        ReentrantLock vaultLock = atmVault.getTransactionLock();
        TransactionLockManager.lockPair(accountLock, vaultLock, "rut tien");
        try {
            if (amount > atmVault.getTotalCash()) {
                throw new InsufficientCashException("ATM does not have enough cash!");
            }
            if (amount > account.getBalance()) {
                throw new InsufficientBalanceException("Insufficient account balance!");
            }

            DispenseResult result = atmVault.planDispense(amount);
            double previousBalance = account.getBalance();
            if (!account.withdraw(amount)) {
                throw new InsufficientBalanceException("Insufficient account balance!");
            }
            try {
                atmVault.applyDispense(result);
            } catch (IllegalArgumentException e) {
                account.setBalance(previousBalance);
                throw e;
            }
            return result;
        } finally {
            TransactionLockManager.unlockPair(accountLock, vaultLock);
        }
    }

    @Override
    public double depositCash(Account account, AtmVault atmVault,
                              int n500k, int n200k, int n100k, int n50k)
            throws InvalidAmountException, ConcurrencyLockException {
        if (n500k < 0 || n200k < 0 || n100k < 0 || n50k < 0) {
            throw new InvalidAmountException("So to tien nap vao khong duoc am.");
        }
        double totalAmount = n500k * 500000.0 + n200k * 200000.0
                + n100k * 100000.0 + n50k * 50000.0;
        if (totalAmount <= 0) {
            throw new InvalidAmountException("Tong so tien nap phai lon hon 0 VND.");
        }

        ReentrantLock accountLock = account.getTransactionLock();
        ReentrantLock vaultLock = atmVault.getTransactionLock();
        TransactionLockManager.lockPair(accountLock, vaultLock, "nap tien");
        try {
            if (!account.deposit(totalAmount)) {
                throw new InvalidAmountException("So du tai khoan vuot qua gioi han.");
            }
            atmVault.addNotes(n500k, n200k, n100k, n50k);
            return totalAmount;
        } finally {
            TransactionLockManager.unlockPair(accountLock, vaultLock);
        }
    }
}
