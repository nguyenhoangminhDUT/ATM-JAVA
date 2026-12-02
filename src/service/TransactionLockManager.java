package service;

import exception.ConcurrencyLockException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

final class TransactionLockManager {
    private static final long LOCK_TIMEOUT_MILLIS = 2000;

    private TransactionLockManager() {
    }

    static void lockPair(ReentrantLock first, ReentrantLock second, String operation)
            throws ConcurrencyLockException {
        boolean firstLocked = false;
        try {
            firstLocked = first.tryLock(LOCK_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
            if (!firstLocked) {
                throw new ConcurrencyLockException("Het thoi gian cho khoa khi " + operation + ".");
            }
            if (!second.tryLock(LOCK_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)) {
                first.unlock();
                firstLocked = false;
                throw new ConcurrencyLockException("Het thoi gian cho khoa khi " + operation + ".");
            }
        } catch (InterruptedException e) {
            if (firstLocked) {
                first.unlock();
            }
            Thread.currentThread().interrupt();
            throw new ConcurrencyLockException("Bi gian doan khi cho khoa de " + operation + ".", e);
        }
    }

    static void unlockPair(ReentrantLock first, ReentrantLock second) {
        second.unlock();
        first.unlock();
    }
}
