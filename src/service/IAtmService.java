 
package service;

import model.Account;
import model.AtmVault;
import model.DispenseResult;
import exception.InvalidAmountException;
import exception.InsufficientBalanceException;
import exception.InsufficientCashException;
import exception.ConcurrencyLockException;

public interface IAtmService {

    void withdrawCash(Account account, AtmVault atmVault,
                      double amount)
            throws InvalidAmountException,
                   InsufficientBalanceException,
                   InsufficientCashException,
                   ConcurrencyLockException;

    DispenseResult withdrawCashWithBreakdown(Account account, AtmVault atmVault,
                                             double amount)
            throws InvalidAmountException,
                   InsufficientBalanceException,
                   InsufficientCashException,
                   ConcurrencyLockException;
}

