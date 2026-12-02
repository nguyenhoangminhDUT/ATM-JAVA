package thread;

import exception.CardLockedException;
import exception.InsufficientBalanceException;
import exception.InsufficientCashException;
import exception.InvalidPinException;
import model.Account;
import model.AtmVault;
import model.DispenseResult;
import service.ATMService;
import service.AccountService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Standalone checks for atomic withdrawals, denomination selection and transfer lock ordering.
 */
public final class ConcurrentTransactionSimulator {

    private ConcurrentTransactionSimulator() {
    }

    public static void main(String[] args) throws Exception {
        testWithdrawalWithoutExactChangeDoesNotMutateBalances();
        testConcurrentWithdrawals();
        testOppositeDirectionTransfers();
        testDepositAndPinManagement();
        System.out.println("All concurrent transaction checks passed.");
    }

    private static void testDepositAndPinManagement() throws Exception {
        Account account = new Account("4001", "PinTest", 1_000_000, "1234");
        AtmVault vault = new AtmVault(1, 0, 0, 0);
        ATMService atmService = new ATMService();
        AccountService accountService = new AccountService();

        double deposited = atmService.depositCash(account, vault, 1, 1, 0, 0);
        check(deposited == 700_000 && account.getBalance() == 1_700_000 && vault.getTotalCash() == 1_200_000,
                "Deposit should credit account and add notes to vault.");

        accountService.changePin(account, "1234", "4321");
        check("4321".equals(account.getPin()), "PIN should be updated after changePin.");

        try {
            accountService.changePin(account, "1234", "9999");
            throw new AssertionError("Expected InvalidPinException for wrong old PIN.");
        } catch (InvalidPinException expected) {
            // expected
        }

        account.incrementFailedAttempts();
        account.incrementFailedAttempts();
        account.incrementFailedAttempts();
        check(account.isLocked(), "Account should lock after 3 failed PIN attempts.");

        try {
            accountService.changePin(account, "4321", "5555");
            throw new AssertionError("Expected CardLockedException when locked.");
        } catch (CardLockedException expected) {
            // expected
        }
    }

    private static void testWithdrawalWithoutExactChangeDoesNotMutateBalances() throws Exception {
        Account account = new Account("1001", "Test", 1_000_000);
        AtmVault vault = new AtmVault(1, 4, 0, 0);
        ATMService service = new ATMService();

        DispenseResult result = service.withdrawCashWithBreakdown(account, vault, 800_000);
        check(result.getCount500k() == 0 && result.getCount200k() == 4,
                "The dispenser should backtrack when the largest note prevents exact change.");
        check(account.getBalance() == 200_000 && vault.getTotalCash() == 500_000,
                "Successful withdrawal should debit the account and vault by the same amount.");

        Account unchangedAccount = new Account("1002", "Test", 500_000);
        AtmVault unchangedVault = new AtmVault(1, 0, 0, 0);
        try {
            service.withdrawCashWithBreakdown(unchangedAccount, unchangedVault, 200_000);
            throw new AssertionError("Expected the vault to reject an unavailable denomination.");
        } catch (InsufficientCashException expected) {
            check(unchangedAccount.getBalance() == 500_000
                            && unchangedVault.getTotalCash() == 500_000,
                    "A failed withdrawal must not change either balance.");
        }
    }

    private static void testConcurrentWithdrawals() throws Exception {
        int requests = 12;
        Account account = new Account("2001", "Test", 500_000);
        AtmVault vault = new AtmVault(0, 0, 5, 0);
        ATMService service = new ATMService();
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try {
            for (int i = 0; i < requests; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        service.withdrawCashWithBreakdown(account, vault, 100_000);
                        return true;
                    } catch (InsufficientBalanceException | InsufficientCashException expected) {
                        return false;
                    }
                }));
            }
            check(ready.await(3, TimeUnit.SECONDS), "Withdrawal workers did not become ready.");
            start.countDown();

            int successfulWithdrawals = 0;
            for (Future<Boolean> result : results) {
                if (result.get(5, TimeUnit.SECONDS)) {
                    successfulWithdrawals++;
                }
            }
            check(successfulWithdrawals == 5, "Exactly five withdrawals should succeed.");
            check(account.getBalance() == 0 && vault.getTotalCash() == 0
                            && vault.getCount100k() == 0,
                    "Concurrent withdrawals must not overspend account funds or vault notes.");
        } finally {
            executor.shutdownNow();
        }
    }

    private static void testOppositeDirectionTransfers() throws Exception {
        Account first = new Account("3001", "First", 1_000_000);
        Account second = new Account("3002", "Second", 1_000_000);
        AccountService service = new AccountService();
        int iterations = 500;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Void> forward = () -> {
                start.await();
                for (int i = 0; i < iterations; i++) {
                    service.transfer(first, second, 100);
                }
                return null;
            };
            Callable<Void> reverse = () -> {
                start.await();
                for (int i = 0; i < iterations; i++) {
                    service.transfer(second, first, 100);
                }
                return null;
            };
            List<Future<Void>> results = new ArrayList<>();
            results.add(executor.submit(forward));
            results.add(executor.submit(reverse));
            start.countDown();
            for (Future<Void> result : results) {
                result.get(8, TimeUnit.SECONDS);
            }
            check(first.getBalance() + second.getBalance() == 2_000_000,
                    "Transfers must preserve the combined account balance.");
            check(first.getBalance() == 1_000_000 && second.getBalance() == 1_000_000,
                    "Opposing equal transfers should restore both initial balances.");
        } finally {
            executor.shutdownNow();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
