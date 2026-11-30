
package service;

import model.Account;
import model.AtmVault;
import model.DispenseResult;
import exception.InvalidAmountException;
import exception.InsufficientBalanceException;
import exception.InsufficientCashException;
import exception.ConcurrencyLockException;
import java.util.concurrent.locks.ReentrantLock;

public class ATMService implements IAtmService  {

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
}
