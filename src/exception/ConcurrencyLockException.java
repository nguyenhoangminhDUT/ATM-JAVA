package exception;

/**
 * Ngoai le duoc nem ra khi co tranh chap khoa (lock contention) hoac qua thoi gian cho tryLock
 * nham ngan chan Deadlock trong giao dich da tuyen.
 */
public class ConcurrencyLockException extends TransactionFailedException {

    public ConcurrencyLockException(String message) {
        super(message);
    }

    public ConcurrencyLockException(String message, Throwable cause) {
        super(message);
        initCause(cause);
    }
}
