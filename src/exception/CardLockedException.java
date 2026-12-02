package exception;

/**
 * Ngoai le duoc nem ra khi the ATM bi khoa (nhap sai ma PIN 3 lan lien tiep
 * hoac bi Quan tri vien khoa thu cong).
 */
public class CardLockedException extends Exception {

    public CardLockedException(String message) {
        super(message);
    }
}
