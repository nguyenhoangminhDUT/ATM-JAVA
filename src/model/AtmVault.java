package model;

import exception.InsufficientCashException;
import exception.InvalidAmountException;
import java.util.concurrent.locks.ReentrantLock;

public class AtmVault {

    private double totalCash;
    private int count500k;
    private int count200k;
    private int count100k;
    private int count50k;
    private boolean denominationTracked;
    private final ReentrantLock transactionLock = new ReentrantLock();

    public AtmVault(double totalCash) {
        this.totalCash = totalCash;
    }

    public AtmVault(int count500k, int count200k, int count100k, int count50k) {
        validateNoteCounts(count500k, count200k, count100k, count50k);
        this.count500k = count500k;
        this.count200k = count200k;
        this.count100k = count100k;
        this.count50k = count50k;
        denominationTracked = true;
        recalculateTotal();
    }

    public void recalculateTotal() {
        transactionLock.lock();
        try {
            totalCash = count500k * 500000.0
                    + count200k * 200000.0
                    + count100k * 100000.0
                    + count50k * 50000.0;
        } finally {
            transactionLock.unlock();
        }
    }

    public double getTotalCash() {
        transactionLock.lock();
        try {
            return totalCash;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setTotalCash(double totalCash) {
        transactionLock.lock();
        try {
            this.totalCash = totalCash;
        } finally {
            transactionLock.unlock();
        }
    }

    public ReentrantLock getTransactionLock() {
        return transactionLock;
    }

    public int getCount500k() {
        transactionLock.lock();
        try {
            return count500k;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setCount500k(int count500k) {
        transactionLock.lock();
        try {
            validateNoteCounts(count500k, count200k, count100k, count50k);
            this.count500k = count500k;
            denominationTracked = true;
            recalculateTotal();
        } finally {
            transactionLock.unlock();
        }
    }

    public int getCount200k() {
        transactionLock.lock();
        try {
            return count200k;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setCount200k(int count200k) {
        transactionLock.lock();
        try {
            validateNoteCounts(count500k, count200k, count100k, count50k);
            this.count200k = count200k;
            denominationTracked = true;
            recalculateTotal();
        } finally {
            transactionLock.unlock();
        }
    }

    public int getCount100k() {
        transactionLock.lock();
        try {
            return count100k;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setCount100k(int count100k) {
        transactionLock.lock();
        try {
            validateNoteCounts(count500k, count200k, count100k, count50k);
            this.count100k = count100k;
            denominationTracked = true;
            recalculateTotal();
        } finally {
            transactionLock.unlock();
        }
    }

    public int getCount50k() {
        transactionLock.lock();
        try {
            return count50k;
        } finally {
            transactionLock.unlock();
        }
    }

    public void setCount50k(int count50k) {
        transactionLock.lock();
        try {
            validateNoteCounts(count500k, count200k, count100k, count50k);
            this.count50k = count50k;
            denominationTracked = true;
            recalculateTotal();
        } finally {
            transactionLock.unlock();
        }
    }

    public boolean addCash(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            return false;
        }
        transactionLock.lock();
        try {
            if (denominationTracked || !Double.isFinite(totalCash + amount)) {
                return false;
            }
            totalCash += amount;
            return true;
        } finally {
            transactionLock.unlock();
        }
    }

    public void addNotes(int n500k, int n200k, int n100k, int n50k) {
        transactionLock.lock();
        try {
            if (n500k < 0 || n200k < 0 || n100k < 0 || n50k < 0) {
                throw new IllegalArgumentException("So to nap vao khong duoc am.");
            }
            int new500k = Math.addExact(count500k, n500k);
            int new200k = Math.addExact(count200k, n200k);
            int new100k = Math.addExact(count100k, n100k);
            int new50k = Math.addExact(count50k, n50k);
            count500k = new500k;
            count200k = new200k;
            count100k = new100k;
            count50k = new50k;
            denominationTracked = true;
            recalculateTotal();
        } finally {
            transactionLock.unlock();
        }
    }

    public boolean removeCash(double amount) {
        try {
            applyDispense(planDispense(amount));
            return true;
        } catch (InvalidAmountException | InsufficientCashException e) {
            return false;
        }
    }

    public DispenseResult planDispense(double amount)
            throws InvalidAmountException, InsufficientCashException {
        transactionLock.lock();
        try {
            if (!Double.isFinite(amount) || amount <= 0 || amount != Math.rint(amount)) {
                throw new InvalidAmountException("So tien rut phai la so nguyen duong.");
            }
            if (amount > totalCash) {
                throw new InsufficientCashException("ATM khong du tien mat.");
            }
            if (!denominationTracked) {
                return new DispenseResult(amount, 0, 0, 0, 0, false);
            }
            if (amount % 50000 != 0) {
                throw new InvalidAmountException("So tien rut phai la boi so cua 50.000 VND.");
            }

            long amountIn50kUnits = (long) (amount / 50000);
            int[] available = {count500k, count200k, count100k, count50k};
            int[] selected = new int[available.length];
            if (!findNotes(0, amountIn50kUnits, available, selected)) {
                throw new InsufficientCashException("Ket khong co du menh gia phu hop de chi dung so tien.");
            }
            return new DispenseResult(amount, selected[0], selected[1],
                    selected[2], selected[3], true);
        } finally {
            transactionLock.unlock();
        }
    }

    public void applyDispense(DispenseResult result) {
        transactionLock.lock();
        try {
            if (result == null || !Double.isFinite(result.getTotalAmount())
                    || result.getTotalAmount() <= 0 || result.getTotalAmount() > totalCash) {
                throw new IllegalArgumentException("Ket qua chi tien khong hop le.");
            }
            if (!result.isDenominationTracked()) {
                if (denominationTracked) {
                    throw new IllegalArgumentException("Ket qua khong khop voi ket tien.");
                }
                totalCash -= result.getTotalAmount();
                return;
            }
            int n500k = result.getCount500k();
            int n200k = result.getCount200k();
            int n100k = result.getCount100k();
            int n50k = result.getCount50k();
            double notesAmount = n500k * 500000.0 + n200k * 200000.0
                    + n100k * 100000.0 + n50k * 50000.0;
            if (!denominationTracked || n500k < 0 || n200k < 0 || n100k < 0 || n50k < 0
                    || n500k > count500k || n200k > count200k
                    || n100k > count100k || n50k > count50k
                    || notesAmount != result.getTotalAmount()) {
                throw new IllegalArgumentException("Ket qua chi tien khong khop voi so to trong ket.");
            }
            count500k -= n500k;
            count200k -= n200k;
            count100k -= n100k;
            count50k -= n50k;
            recalculateTotal();
        } finally {
            transactionLock.unlock();
        }
    }

    private boolean findNotes(int index, long remaining, int[] available, int[] selected) {
        int[] unitValues = {10, 4, 2, 1};
        if (index == unitValues.length - 1) {
            if (remaining <= available[index]) {
                selected[index] = (int) remaining;
                return true;
            }
            return false;
        }

        int maxCount = (int) Math.min(available[index], remaining / unitValues[index]);
        for (int count = maxCount; count >= 0; count--) {
            long nextRemaining = remaining - (long) count * unitValues[index];
            if (findNotes(index + 1, nextRemaining, available, selected)) {
                selected[index] = count;
                return true;
            }
        }
        return false;
    }

    private static void validateNoteCounts(int n500k, int n200k, int n100k, int n50k) {
        if (n500k < 0 || n200k < 0 || n100k < 0 || n50k < 0) {
            throw new IllegalArgumentException("So to tien trong ket khong duoc am.");
        }
    }

    public void displayCash() {
        transactionLock.lock();
        try {
            System.out.println("Total cash in ATM: " + String.format("%,.0f VND", totalCash));
            System.out.println("  500k: " + count500k + " to | 200k: " + count200k
                    + " to | 100k: " + count100k + " to | 50k: " + count50k + " to");
        } finally {
            transactionLock.unlock();
        }
    }
}
